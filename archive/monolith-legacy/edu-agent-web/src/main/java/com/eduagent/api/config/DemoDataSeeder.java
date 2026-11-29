package com.eduagent.api.config;

import com.eduagent.spi.model.CitationRecord;
import com.eduagent.spi.model.ConversationRecord;
import com.eduagent.spi.model.MessageRecord;
import com.eduagent.spi.model.TraceRecord;
import com.eduagent.spi.port.ConversationPort;
import com.eduagent.spi.port.TracePort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 演示数据：为学员与教师预置会话、消息、引用与轨迹，便于直接体验回放与引用溯源。
 *
 * <p>该组件在容器启动后（{@code @PostConstruct}）执行一次，属于演示环境初始化逻辑，
 * 不对外暴露接口，也不做鉴权处理；写入的数据通过 {@link ConversationPort} 与 {@link TracePort} 持久化。</p>
 */
@Component
public class DemoDataSeeder {

    /** 时间戳格式化模板：yyyy-MM-dd HH:mm:ss，用于生成演示数据中的时间字符串。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 会话数据端口，负责写入会话、消息与引用。 */
    private final ConversationPort conversations;

    /** 轨迹数据端口，负责写入各步骤执行轨迹。 */
    private final TracePort traces;

    /**
     * 构造函数，注入会话与轨迹端口。
     *
     * @param conversations 会话数据端口
     * @param traces        轨迹数据端口
     */
    public DemoDataSeeder(ConversationPort conversations, TracePort traces) {
        this.conversations = conversations;
        this.traces = traces;
    }

    /**
     * 初始化演示数据入口：仅当演示学员账号尚无会话时才写入，保证幂等。
     */
    @PostConstruct
    public void seed() {
        // 以演示学员是否已有会话作为判重依据，已存在则跳过，避免重复灌数
        if (!conversations.listConversations("T-1001", "U-1001").isEmpty()) {
            return;
        }
        // 分别预置学员与教师两个视角的演示数据
        seedStudent();
        seedTeacher();
    }

    /**
     * 预置学员演示数据：两条会话（故障排查、PID 整定），含消息、引用与执行轨迹。
     */
    private void seedStudent() {
        // ---- 会话一：伺服电机复位失败排查 ----
        String c1 = "CV-DEMO-001";
        // 会话时间基准：当前时间前 3 小时
        LocalDateTime t1 = LocalDateTime.now().minusHours(3);
        // 写入会话：含轮次、token 用量、创建与更新时间
        conversations.saveConversation(new ConversationRecord(c1, "T-1001", "U-1001", "AG-01",
                "教学助理", "伺服电机复位失败排查", "active", 4, 4820, 26400,
                t1.format(TS), t1.plusMinutes(4).format(TS)));
        // 写入学员提问消息（输入 token 记为 0，由助手消息统一计量）
        conversations.saveMessage(new MessageRecord("MSG-DEMO-001", c1, "user",
                "实验课上伺服电机复位失败，驱动器显示 AL.32，我该怎么排查？", "tr-demo-001", 0, 0,
                null, t1.format(TS)));
        // 助手回答正文：含结论、操作步骤与引用依据三段结构
        String a1 = "### 结论\n根据《伺服电机复位故障排查手册》第 12 页：AL.32 表示驱动器过载保护动作，"
                + "应先检查机械卡滞与负载，再等待驱动器散热 5 分钟后复位。[1]\n\n"
                + "### 操作与排查步骤\n1. 断开使能，检查电机与丝杠是否卡滞 [1]\n"
                + "2. 测量三相电流是否平衡，确认负载率参数 [3]\n"
                + "3. 检查急停与安全门回路是否闭合 [2]\n"
                + "4. 等待 5 分钟后长按 RESET 键 3 秒清除报警 [3]\n"
                + "5. 连续三次失败必须停止操作并联系教师 [2]\n\n"
                + "### 依据\n[1] 《伺服电机复位故障排查手册》· 第 12 页 · 第 5 章 复位失败故障树\n"
                + "[2] 《伺服电机复位故障排查手册》· 第 18 页 · 第 5 章 复位标准操作步骤\n"
                + "[3] 《伺服电机复位故障排查手册》· 第 26 页 · 第 6 章 AL.32 过载保护处理\n\n"
                + "> Prompt v12 · 场景：教学答疑 · 回答已做引用校验与敏感信息脱敏。";
        // 写入助手回答消息，反馈标记为 "up"（用户点赞）
        conversations.saveMessage(new MessageRecord("MSG-DEMO-002", c1, "assistant", a1,
                "tr-demo-001", 2410, 2860, "up", t1.plusMinutes(4).format(TS)));
        // 写入三条引用记录：序号、文档、知识库、页码、章节、片段与相似度得分
        conversations.saveCitations("MSG-DEMO-002", List.of(
                new CitationRecord("MSG-DEMO-002", 1, "D-1001", "伺服电机复位故障排查手册", "KB-01",
                        "机电实训教材库", 12, "第 5 章 复位失败故障树",
                        "AL.32 表示过载保护动作，需检查负载是否卡滞并等待驱动器散热 5 分钟后再复位。", 0.912),
                new CitationRecord("MSG-DEMO-002", 2, "D-1001", "伺服电机复位故障排查手册", "KB-01",
                        "机电实训教材库", 18, "第 5 章 复位标准操作步骤",
                        "连续三次复位失败，应停止操作并联系实训教师，禁止短接安全回路。", 0.884),
                new CitationRecord("MSG-DEMO-002", 3, "D-1001", "伺服电机复位故障排查手册", "KB-01",
                        "机电实训教材库", 26, "第 6 章 AL.32 过载保护处理",
                        "排除机械卡滞并等待 5 分钟后，长按 RESET 键 3 秒清除报警。", 0.861)));
        // 写入一次问答的执行轨迹：规划、检索、工具调用、模型路由、引用校验与用量计量
        trace(c1, "tr-demo-001", 1, "PLAN", "意图识别与规划", "仿真实训与设备操作 / medium", 6, t1);
        trace(c1, "tr-demo-001", 2, "RETRIEVAL", "混合检索", "命中 3 条：伺服电机复位故障排查手册", 218, t1);
        trace(c1, "tr-demo-001", 3, "TOOL", "MCP 工具 · simulation.get_device_state",
                "设备 DCS-301 当前处于故障停机状态", 186, t1);
        trace(c1, "tr-demo-001", 4, "ROUTE", "模型网关路由", "qwen2.5-72b-instruct", 8, t1);
        trace(c1, "tr-demo-001", 6, "CITATION", "引用校验", "3 条引用全部通过", 5, t1);
        trace(c1, "tr-demo-001", 7, "USAGE", "用量计量", "2,410 + 1,126 tokens", 2, t1);

        // ---- 会话二：温控回路 PID 整定 ----
        String c2 = "CV-DEMO-002";
        // 会话时间基准：昨天再往前 2 小时
        LocalDateTime t2 = LocalDateTime.now().minusDays(1).minusHours(2);
        conversations.saveConversation(new ConversationRecord(c2, "T-1001", "U-1001", "AG-02",
                "仿真实训教练", "实验四 温控回路 PID 整定", "active", 2, 3260, 18200,
                t2.format(TS), t2.plusMinutes(3).format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-003", c2, "user",
                "温控回路温度一直振荡，PID 参数应该怎么整定？", "tr-demo-002", 0, 0, null, t2.format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-004", c2, "assistant",
                "### 结论\n按“先比例、再积分、最后微分”的顺序整定。先将积分时间置最大、微分置零，"
                        + "比例带由 20% 逐步减小至出现 1/4 衰减振荡。[1]\n\n"
                        + "### 操作与排查步骤\n1. 记录临界比例度与临界周期 [1]\n"
                        + "2. 积分时间取临界周期的 0.5 倍 [1]\n"
                        + "3. 微分时间取积分时间的 0.125 倍 [1]\n"
                        + "4. 每次修改后等待 2 个完整振荡周期再观察 [2]\n\n"
                        + "### 依据\n[1] 《DCS 温控回路实验指导书》· 第 18 页 · 实验三 PID 参数整定\n"
                        + "[2] 《DCS 温控回路实验指导书》· 第 24 页 · 实验三 数据记录要求\n\n"
                        + "> Prompt v8 · 场景：仿真实训 · 回答已做引用校验与敏感信息脱敏。",
                "tr-demo-002", 1640, 2210, "up", t2.plusMinutes(3).format(TS)));
        // 写入两条引用记录
        conversations.saveCitations("MSG-DEMO-004", List.of(
                new CitationRecord("MSG-DEMO-004", 1, "D-1002", "DCS 温控回路实验指导书", "KB-01",
                        "机电实训教材库", 18, "实验三 PID 参数整定",
                        "整定顺序为先比例、再积分、最后微分。积分时间取临界周期的 0.5 倍。", 0.903),
                new CitationRecord("MSG-DEMO-004", 2, "D-1002", "DCS 温控回路实验指导书", "KB-01",
                        "机电实训教材库", 24, "实验三 数据记录要求",
                        "每次修改参数后应等待 2 个完整振荡周期再观察曲线。", 0.867)));
        // 写入本次问答的执行轨迹（该场景无工具调用，步骤编号跳过 4）
        trace(c2, "tr-demo-002", 1, "PLAN", "意图识别与规划", "仿真实训与设备操作 / medium", 5, t2);
        trace(c2, "tr-demo-002", 2, "RETRIEVAL", "混合检索", "命中 2 条：DCS 温控回路实验指导书", 196, t2);
        trace(c2, "tr-demo-002", 3, "ROUTE", "模型网关路由", "deepseek-v3", 6, t2);
        trace(c2, "tr-demo-002", 5, "CITATION", "引用校验", "2 条引用全部通过", 4, t2);
    }

    /**
     * 预置教师演示数据：两条会话（教务统计、实训报告评分），含消息与执行轨迹。
     */
    private void seedTeacher() {
        // ---- 会话三：本周实训课出勤率统计 ----
        String c3 = "CV-DEMO-003";
        // 会话时间基准：当前时间前 5 小时
        LocalDateTime t3 = LocalDateTime.now().minusHours(5);
        conversations.saveConversation(new ConversationRecord(c3, "T-1001", "U-1002", "AG-04",
                "教务数据助手", "本周实训课出勤率统计", "active", 4, 2840, 9600,
                t3.format(TS), t3.plusMinutes(2).format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-005", c3, "user",
                "帮我统计机电 2301 本周实训课出勤率，并列出缺勤学生。", "tr-demo-003", 0, 0, null, t3.format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-006", c3, "assistant",
                "### 结论\n机电 2301 本周实训课出勤率为 **94.2%**，应到 32 人次、实到 30 人，迟到 1 人、缺勤 1 人，"
                        + "高于年级平均 2.1 个百分点。\n\n"
                        + "### 出勤数据\n| 指标 | 数值 |\n|---|---|\n| 课程 | 机电一体化实训 |\n"
                        + "| 出勤率 | 94.2% |\n| 应到 / 实到 | 32 次 / 30 人 |\n\n"
                        + "**缺勤名单**：张一鸣（病假，1 次）。\n\n"
                        + "> 数据来自教务系统，已按当前组织权限过滤，学生姓名已按字段权限脱敏。",
                "tr-demo-003", 1180, 1420, "up", t3.plusMinutes(2).format(TS)));
        // 教务查询轨迹：规划 → 教务工具调用 → 模型路由，无引用校验环节
        trace(c3, "tr-demo-003", 1, "PLAN", "意图识别与规划", "教务数据查询 / medium", 4, t3);
        trace(c3, "tr-demo-003", 2, "TOOL", "MCP 工具 · academic.query_attendance",
                "机电 2301 出勤率 94.2%", 312, t3);
        trace(c3, "tr-demo-003", 3, "ROUTE", "模型网关路由", "gpt-4.1-mini", 5, t3);

        // ---- 会话四：实训报告评分 ----
        String c4 = "CV-DEMO-004";
        // 会话时间基准：两天前
        LocalDateTime t4 = LocalDateTime.now().minusDays(2);
        conversations.saveConversation(new ConversationRecord(c4, "T-1001", "U-1002", "AG-03",
                "出题评分官", "机电 2301 实训报告评分", "active", 2, 5240, 31200,
                t4.format(TS), t4.plusMinutes(6).format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-007", c4, "user",
                "按评分量表批改这份实训报告，并指出主要扣分点。", "tr-demo-004", 0, 0, null, t4.format(TS)));
        conversations.saveMessage(new MessageRecord("MSG-DEMO-008", c4, "assistant",
                "### 评分结果\n总分 **86 / 100**，等级良好。\n\n"
                        + "| 评分项 | 得分 | 评语 |\n|---|---|---|\n"
                        + "| 操作顺序 | 24 / 30 | 步骤完整，回零前未确认安全门状态 |\n"
                        + "| 关键点覆盖 | 28 / 30 | 故障树分析到位 |\n"
                        + "| 数据记录 | 18 / 20 | 记录完整 |\n"
                        + "| 安全规范 | 16 / 20 | 缺少连续三次失败后的停机说明 |\n\n"
                        + "> 评分结果需教师确认后写入成绩系统。",
                "tr-demo-004", 2860, 4180, null, t4.plusMinutes(6).format(TS)));
        // 评分轨迹：规划 → 评分工具调用 → 模型路由
        trace(c4, "tr-demo-004", 1, "PLAN", "意图识别与规划", "出题与评分 / medium", 4, t4);
        trace(c4, "tr-demo-004", 2, "TOOL", "MCP 工具 · exam.grade_answer", "主观题评分完成，总分 86 / 100", 880, t4);
        trace(c4, "tr-demo-004", 3, "ROUTE", "模型网关路由", "qwen2.5-72b-instruct", 7, t4);
    }

    /**
     * 构造并写入一条执行轨迹记录。
     *
     * @param conversationId 会话 ID
     * @param traceId        轨迹批次 ID（同一次问答共享）
     * @param step           步骤序号（从 1 开始）
     * @param type           步骤类型（PLAN / RETRIEVAL / TOOL / ROUTE / CITATION / USAGE 等）
     * @param name           步骤名称
     * @param output         步骤产出摘要
     * @param duration       步骤耗时，单位：毫秒
     * @param at             发生时间
     */
    private void trace(String conversationId, String traceId, int step, String type, String name,
                       String output, long duration, LocalDateTime at) {
        // 轨迹主键由会话 ID 与步骤序号拼装，保证唯一
        traces.record(new TraceRecord("TR-" + conversationId + "-" + step, traceId, conversationId, step,
                type, name, "会话请求", output, duration, "success", at.format(TS)));
    }
}
