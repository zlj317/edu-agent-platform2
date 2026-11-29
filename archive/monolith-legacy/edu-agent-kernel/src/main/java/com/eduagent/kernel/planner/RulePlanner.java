package com.eduagent.kernel.planner;

import com.eduagent.spi.core.Planner;
import com.eduagent.spi.model.Plan;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则 + 启发式 Planner：意图识别、复杂度分级与短路策略（FR-02 / FR-04）。
 * <p>
 * 在平台中的位置：ChatService 在记忆召回之后调用 {@link #plan} 生成执行计划（Plan），
 * 决定是否需要检索、是否调用工具、推荐模型，并写入轨迹用于解释。
 * 依赖：实现 SPI 的 {@link Planner}，无外部调用。
 * 关键规则：演示环境不调用外部 LLM 做规划，生产环境可由 LLMPlanner 替换；
 * 寒暄或超短问题会走 simple 短路路径，跳过检索与工具。
 */
@Service
public class RulePlanner implements Planner {

    /**
     * 生成执行计划。
     *
     * @param question       用户问题原文，可为 null（视为空串）
     * @param availableTools Agent 已授权的工具名列表，仅用于步骤描述与数量统计
     * @param memorySummary  记忆召回的摘要，当前版本不参与决策
     * @return 包含复杂度、意图、检索/工具开关、步骤链、解释与模型提示的 {@link Plan}
     */
    @Override
    public Plan plan(String question, List<String> availableTools, String memorySummary) {
        String q = question == null ? "" : question;
        String intent = intent(q);
        String complexity = complexity(q, intent);
        // simple 用例走短路：不做检索，直接生成
        boolean simple = "simple".equals(complexity);
        // 非简单问题且不是纯寒暄/致谢时才需要检索
        boolean needRetrieval = !simple && !q.matches("^(你好|hi|hello|谢谢|在吗)[!！。.\\s]*$");
        // 命中业务关键词（设备/考勤/成绩/出题/评分/工单等）才进入工具调用分支
        boolean needTools = q.matches(".*(设备|状态|故障码|复位|考勤|出勤|成绩|出题|评分|工单|画像).*");

        List<Plan.Step> steps = new ArrayList<>();
        // s1：意图识别与复杂度分级，是后续所有步骤的根节点
        steps.add(new Plan.Step("s1", "意图识别与复杂度分级", "ROUTE",
                "识别为「" + intent + "」，复杂度 " + complexity + "，可用工具 " + availableTools.size() + " 个", List.of()));
        if (needRetrieval) {
            steps.add(new Plan.Step("s2", "混合检索（向量 + BM25 + RRF + 重排）", "RETRIEVAL",
                    "按租户与知识库权限过滤，召回 top-5 并校验引用", List.of("s1")));
        }
        if (needTools) {
            steps.add(new Plan.Step("s3", "MCP 工具调用", "TOOL",
                    "权限前置过滤后选择只读工具并行执行，写操作请求人工确认", List.of("s1")));
        }
        // s4 生成、s5 校验始终保留，构成完整的“生成 + 引用校验”闭环
        steps.add(new Plan.Step("s4", "上下文装配与生成", "GENERATE",
                "组装记忆、知识片段与工具观察结果，按 Token 预算裁剪后生成", List.of("s1")));
        steps.add(new Plan.Step("s5", "引用校验与用量计量", "VALIDATE",
                "无引用则拒答；写入轨迹、用量与审计", List.of("s4")));

        // 按场景推荐模型：仿真实训偏长上下文，教务查询偏轻量低成本
        String modelHint = intent.contains("仿真") ? "deepseek-v3"
                : intent.contains("教务") ? "gpt-4.1-mini"
                : "qwen2.5-72b-instruct";
        String rationale = simple
                ? "简单问答走短路路径，不触发检索与规划，直接生成"
                : "问题涉及" + intent + "，需要检索与" + (needTools ? "工具调用" : "多轮上下文") + "后生成";
        return new Plan(complexity, intent, needRetrieval, needTools, steps, rationale, modelHint);
    }

    /**
     * 通过关键词正则识别业务意图，按“越具体越优先”的顺序匹配。
     *
     * @param q 问题原文
     * @return 意图中文标签（仿真实训与设备操作 / 教务数据查询 / 出题与评分 / 安全合规 /
     *         护理实训 / 寒暄 / 教学答疑）
     */
    private String intent(String q) {
        if (q.matches(".*(设备|仿真|实验|复位|故障码|报警|电机|PLC|对刀).*")) {
            return "仿真实训与设备操作";
        }
        if (q.matches(".*(考勤|出勤|成绩|课时|教务|补训|请假).*")) {
            return "教务数据查询";
        }
        if (q.matches(".*(出题|试题|评分|批改|Rubric|量表).*")) {
            return "出题与评分";
        }
        if (q.matches(".*(安全|危化|应急|泄漏|防护).*")) {
            return "安全合规";
        }
        if (q.matches(".*(输液|护理|无菌|穿刺).*")) {
            return "护理实训";
        }
        if (q.matches(".*(你好|hi|hello|谢谢|在吗).*")) {
            return "寒暄";
        }
        return "教学答疑";
    }

    /**
     * 复杂度分级：决定是否走 simple 短路。
     * <p>规则：寒暄恒为 simple；长度 &lt; 12 且不含“步骤/排查”视为 simple；
     * 长度 &gt; 60 或含批量/综合分析类词视为 complex；其余为 medium。
     *
     * @param q      问题原文
     * @param intent 已识别的意图
     * @return 复杂度等级 simple / medium / complex
     */
    private String complexity(String q, String intent) {
        if ("寒暄".equals(intent)) {
            return "simple";
        }
        if (q.length() < 12 && !q.contains("步骤") && !q.contains("排查")) {
            return "simple";
        }
        if (q.length() > 60 || q.matches(".*(批改|批量|生成.*套|综合分析|对比).*")) {
            return "complex";
        }
        return "medium";
    }
}
