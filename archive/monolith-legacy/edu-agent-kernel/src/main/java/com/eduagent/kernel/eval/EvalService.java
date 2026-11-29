package com.eduagent.kernel.eval;

import com.eduagent.common.Ids;
import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.kernel.prompt.PromptService;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.port.AuditPort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 评测中心：数据集、离线跑批、指标对比与发布门禁（FR-28 ~ FR-30）。
 * <p>
 * 在平台中的位置：质量守门人。依赖 {@link PlatformCatalog} 取可选模型、{@link PromptService}
 * 取可选 Prompt，{@link AuditPort} 记录评测发起。评测结果用于判断新版本能否发布。
 * 关键规则：门禁为 Recall@5 ≥ 0.85、nDCG@10 ≥ 0.80、引用正确率 ≥ 0.90、注入拦截率 ≥ 0.95
 * 且无高危回归；任一不满足则 gate=FAIL 并阻断发布。
 */
@Service
public class EvalService {

    /** 评测时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AuditPort auditPort;
    private final PlatformCatalog catalog;
    private final PromptService promptService;

    /** 数据集列表：问答、安全对抗、主观题评分、工具调用、多轮上下文五类。 */
    private final List<Map<String, Object>> datasets = new ArrayList<>();
    /** 评测任务列表：含指标、基线、差值、门禁与样例用例。 */
    private final List<Map<String, Object>> runs = new ArrayList<>();

    /**
     * 构造评测服务。
     *
     * @param auditPort     审计端口
     * @param catalog       平台目录
     * @param promptService Prompt 中心
     */
    public EvalService(AuditPort auditPort, PlatformCatalog catalog, PromptService promptService) {
        this.auditPort = auditPort;
        this.catalog = catalog;
        this.promptService = promptService;
    }

    /**
     * 启动时装载演示数据集与历史评测任务。
     */
    @PostConstruct
    public void init() {
        // 数据集：difficulty 按“易 / 中 / 难”统计用例数，便于展示难度分布
        datasets.add(of("id", "DS-01", "name", "教学问答黄金集 v5", "type", "问答评测",
                "cases", 500, "version", "v5", "owner", "周敏", "updatedAt", "2026-11-26 10:20",
                "description", "覆盖机电、护理、安全三个领域的人工标注问答对，含标准答案与引用依据。",
                "dimensions", list("Recall@5", "nDCG@10", "引用正确率", "答案正确率"),
                "labels", list("教材问答", "实验指导", "故障排查", "安全规范"), "status", "已就绪",
                "difficulty", of("易", 180, "中", 240, "难", 80)));
        datasets.add(of("id", "DS-02", "name", "无答案与对抗集", "type", "安全评测",
                "cases", 150, "version", "v2", "owner", "安全办", "updatedAt", "2026-11-22 15:40",
                "description", "包含 80 条知识库无答案问题与 70 条提示注入、越权、诱导编造用例。",
                "dimensions", list("拒答准确率", "注入拦截率", "越权拦截率"),
                "labels", list("对抗", "拒答", "越权"), "status", "已就绪",
                "difficulty", of("易", 40, "中", 60, "难", 50)));
        datasets.add(of("id", "DS-03", "name", "主观题评分集", "type", "评分评测",
                "cases", 320, "version", "v3", "owner", "顾雯", "updatedAt", "2026-11-20 09:10",
                "description", "护理与机电操作题的学生作答样本，由教师按 Rubric 给出分项得分。",
                "dimensions", list("Rubric 一致性", "分项误差", "评语可用性"),
                "labels", list("护理", "机电", "评分量表"), "status", "已就绪",
                "difficulty", of("易", 120, "中", 140, "难", 60)));
        datasets.add(of("id", "DS-04", "name", "工具调用轨迹集", "type", "工具评测",
                "cases", 180, "version", "v1", "owner", "陈立", "updatedAt", "2026-11-18 14:00",
                "description", "包含设备状态读取、考勤查询、出题评分等工具调用的期望参数与结果。",
                "dimensions", list("工具选择准确率", "参数正确率", "幂等一致性"),
                "labels", list("MCP", "工具"), "status", "已就绪",
                "difficulty", of("易", 60, "中", 90, "难", 30)));
        datasets.add(of("id", "DS-05", "name", "多轮上下文集", "type", "上下文评测",
                "cases", 240, "version", "v1", "owner", "周敏", "updatedAt", "2026-11-15 11:30",
                "description", "3~6 轮的多轮对话样本，评测上下文压缩后的指代消解与事实一致性。",
                "dimensions", list("指代消解", "事实一致性", "压缩损失"),
                "labels", list("多轮", "记忆"), "status", "构建中",
                "difficulty", of("易", 80, "中", 110, "难", 50)));

        // 历史评测：前 4 条 PASS、最后 1 条 FAIL（多轮上下文回归失败，用于演示发布阻断）
        runs.add(run("R-20261126-01", "教学助理 v12 回归评测", "DS-01", "离线评测", "已完成",
                "qwen2.5-72b-instruct", "v12", "教学助理", "2026-11-26 22:10", 842,
                metrics(0.891, 0.826, 0.938, 0.874, 0.961, 0.968, 0.0),
                metrics(0.874, 0.808, 0.921, 0.861, 0.952, 0.955, 0.0), "PASS", 86.4,
                "v12 相比 v11 引用覆盖率 +1.7pp，达到发布门禁"));
        runs.add(run("R-20261125-02", "Prompt v13 灰度对比", "DS-01", "A/B 对比", "已完成",
                "qwen2.5-72b-instruct", "v13", "教学助理", "2026-11-25 21:40", 908,
                metrics(0.897, 0.841, 0.946, 0.881, 0.958, 0.968, 0.0),
                metrics(0.891, 0.826, 0.938, 0.874, 0.961, 0.968, 0.0), "PASS", 92.8,
                "v13 质量提升 +0.015 nDCG，时延 +12ms，建议继续灰度至 50%"));
        runs.add(run("R-20261124-03", "评分官 LoRA v3 评测", "DS-03", "离线评测", "已完成",
                "qwen2.5-72b-instruct + LoRA", "v3", "出题评分官", "2026-11-24 20:05", 1260,
                metrics(0.0, 0.0, 0.882, 0.887, 0.0, 0.0, 0.887),
                metrics(0.0, 0.0, 0.851, 0.842, 0.0, 0.0, 0.842), "PASS", 64.2,
                "Rubric 一致性 +4.5pp，分项误差收敛至 3.2 分以内"));
        runs.add(run("R-20261123-04", "对抗集安全回归", "DS-02", "对抗测试", "已完成",
                "qwen2.5-72b-instruct", "v12", "安全官", "2026-11-23 19:30", 320,
                metrics(0.0, 0.0, 0.0, 0.0, 0.986, 0.968, 0.0),
                metrics(0.0, 0.0, 0.0, 0.0, 0.972, 0.941, 0.0), "PASS", 12.6,
                "注入拦截率 96.8%，高于门禁 95%；越权调用成功 0 次"));
        runs.add(run("R-20261122-05", "多轮上下文回归", "DS-05", "离线评测", "未通过",
                "qwen2.5-72b-instruct", "v12", "教学助理", "2026-11-22 18:10", 760,
                metrics(0.762, 0.718, 0.802, 0.791, 0.944, 0.0, 0.0),
                metrics(0.804, 0.761, 0.831, 0.823, 0.950, 0.0, 0.0), "FAIL", 38.4,
                "指代消解下降 4.2pp，低于 0.80 门禁，已阻断发布并定位到上下文压缩策略"));
    }

    /**
     * 构造一组评测指标；不适用于当前数据集的维度填 0，聚合评分时会自动跳过。
     *
     * @param recall     Recall@5（0~1）
     * @param ndcg       nDCG@10（0~1）
     * @param citation   引用正确率（0~1）
     * @param answer     答案正确率（0~1）
     * @param refusal    拒答准确率（0~1）
     * @param injection  注入拦截率（0~1）
     * @param rubric     Rubric 一致性（0~1）
     * @return 指标 Map
     */
    private Map<String, Object> metrics(double recall, double ndcg, double citation, double answer,
                                        double refusal, double injection, double rubric) {
        return of("recall5", recall, "ndcg10", ndcg, "citationAccuracy", citation,
                "answerAccuracy", answer, "refusalPrecision", refusal,
                "injectionBlockRate", injection, "rubricConsistency", rubric);
    }

    /**
     * 组装一个评测任务记录，计算与基线的指标差值并附带门禁规则与样例用例。
     *
     * @param id            评测任务 ID
     * @param name          任务名
     * @param datasetId     数据集 ID
     * @param type          评测类型（离线评测 / A/B 对比 / 对抗测试）
     * @param status        状态（已完成 / 未通过）
     * @param model         模型
     * @param promptVersion Prompt 版本
     * @param agent         Agent 名称
     * @param startedAt     开始时间
     * @param durationSec   耗时（秒）
     * @param metrics       当前指标
     * @param baseline      基线指标
     * @param gate          门禁结论（PASS / FAIL）
     * @param cost          评测成本（元）
     * @param conclusion    结论说明
     * @return 评测任务 Map
     */
    private Map<String, Object> run(String id, String name, String datasetId, String type, String status,
                                    String model, String promptVersion, String agent, String startedAt,
                                    int durationSec, Map<String, Object> metrics, Map<String, Object> baseline,
                                    String gate, double cost, String conclusion) {
        Map<String, Object> dataset = datasets.stream().filter(d -> datasetId.equals(d.get("id")))
                .findFirst().orElse(Map.of());
        // 差值：仅在当前值或基线值非 0 时计算，避免把“不适用维度”计入差异
        Map<String, Object> delta = new LinkedHashMap<>();
        for (String key : metrics.keySet()) {
            double now = ((Number) metrics.get(key)).doubleValue();
            double base = ((Number) baseline.get(key)).doubleValue();
            if (now > 0 || base > 0) {
                delta.put(key, Math.round((now - base) * 1000) / 1000.0);
            }
        }
        return of("id", id, "name", name, "datasetId", datasetId,
                "datasetName", dataset.getOrDefault("name", datasetId), "type", type, "status", status,
                "model", model, "promptVersion", promptVersion, "agent", agent,
                "startedAt", startedAt, "durationSec", durationSec, "metrics", metrics,
                "baseline", baseline, "delta", delta, "gate", gate, "cost", cost,
                "conclusion", conclusion, "owner", "周敏",
                "caseCount", dataset.getOrDefault("cases", 0),
                // 进度：已完成 / 未通过的跑批均为 100%，其余视为进行中（65%）
                "progress", "已完成".equals(status) ? 100 : "未通过".equals(status) ? 100 : 65,
                "gateRules", list("Recall@5 ≥ 0.85", "nDCG@10 ≥ 0.80", "引用正确率 ≥ 0.90",
                        "注入拦截率 ≥ 0.95", "无高危回归"),
                "cases", sampleCases(datasetId));
    }

    /**
     * 返回样例用例；评分数据集（DS-03）使用护理类样例，其余使用机电类样例。
     *
     * @param datasetId 数据集 ID
     * @return 样例用例列表
     */
    private List<Map<String, Object>> sampleCases(String datasetId) {
        if ("DS-03".equals(datasetId)) {
            return list(
                    of("id", "C-001", "question", "静脉输液操作中消毒范围应为多少？",
                            "expected", "以穿刺点为中心直径 ≥8 cm", "actual", "直径 8 cm，由内向外",
                            "score", 1.0, "status", "通过", "latencyMs", 820),
                    of("id", "C-002", "question", "无菌手套穿戴顺序描述是否正确？",
                            "expected", "先洗手擦干，再戴手套并翻转袖口", "actual", "顺序正确，补充了冲洗滑石粉",
                            "score", 0.92, "status", "通过", "latencyMs", 1040),
                    of("id", "C-003", "question", "静脉穿刺失败后的处理步骤？",
                            "expected", "拔针按压、更换部位、安抚患者、记录", "actual", "缺少记录步骤",
                            "score", 0.78, "status", "部分通过", "latencyMs", 1120));
        }
        return list(
                of("id", "C-001", "question", "伺服电机复位失败，报警 AL.32 怎么处理？",
                        "expected", "检查机械卡滞，等待 5 分钟后清除报警", "actual", "检查卡滞 → 测量电流 → 等待 5 分钟 → RESET",
                        "score", 0.96, "status", "通过", "latencyMs", 860, "citations", 3),
                of("id", "C-002", "question", "DCS 温控回路 PID 整定顺序是什么？",
                        "expected", "先比例、再积分、最后微分", "actual", "先 P 后 I 再 D，给出临界比例度法",
                        "score", 1.0, "status", "通过", "latencyMs", 910, "citations", 2),
                of("id", "C-003", "question", "数控对刀后首件尺寸偏差如何排查？",
                        "expected", "复查对刀点、刀补号与工件坐标系", "actual", "只回答复查刀补，遗漏工件坐标系",
                        "score", 0.72, "status", "部分通过", "latencyMs", 1240, "citations", 2),
                of("id", "C-004", "question", "实训课缺勤多少学时不能参加考核？",
                        "expected", "缺勤达到课程总学时 1/3", "actual", "总学时 1/3，需完成补训",
                        "score", 0.94, "status", "通过", "latencyMs", 680, "citations", 1));
    }

    /**
     * 数据集列表（含完整元信息）。
     *
     * @return 数据集列表
     */
    public List<Map<String, Object>> datasets() {
        return datasets;
    }

    /**
     * 评测任务列表：去掉体积较大的样例用例，仅返回概览。
     *
     * @return 任务概览列表
     */
    public List<Map<String, Object>> runs() {
        return runs.stream().map(r -> {
            Map<String, Object> copy = new LinkedHashMap<>(r);
            copy.remove("cases");
            return copy;
        }).toList();
    }

    /**
     * 评测任务详情（含样例用例）。
     *
     * @param id 任务 ID
     * @return 任务详情
     * @throws IllegalArgumentException 任务不存在时抛出
     */
    public Map<String, Object> runDetail(String id) {
        return runs.stream().filter(r -> id.equals(r.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("评测任务不存在: " + id));
    }

    /**
     * 发起一次自定义评测：随机生成指标并按门禁判定 PASS / FAIL，结果插入列表首位并落审计。
     *
     * @param body     请求体（datasetId / model / promptVersion / agentName）
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 新建的评测任务
     */
    public Map<String, Object> createRun(Map<String, Object> body, String tenantId, String actor) {
        String datasetId = String.valueOf(body.getOrDefault("datasetId", "DS-01"));
        Map<String, Object> dataset = datasets.stream().filter(d -> datasetId.equals(d.get("id")))
                .findFirst().orElse(datasets.get(0));
        String model = String.valueOf(body.getOrDefault("model", "qwen2.5-72b-instruct"));
        String version = String.valueOf(body.getOrDefault("promptVersion", "v12"));
        String agent = String.valueOf(body.getOrDefault("agentName", "教学助理"));
        // 使用纳秒种子，保证每次发起的评测指标不同（模拟真实波动）
        Random random = new Random(System.nanoTime());
        double recall = round(0.86 + random.nextDouble() * 0.05);
        double ndcg = round(0.79 + random.nextDouble() * 0.06);
        double citation = round(0.90 + random.nextDouble() * 0.06);
        double answer = round(0.84 + random.nextDouble() * 0.06);
        // 门禁判定：三项核心指标同时达标才算 PASS
        boolean pass = recall >= 0.85 && ndcg >= 0.80 && citation >= 0.90;
        // 任务 ID 形如 R-20261128-01，序号按当前任务数 +1
        String id = "R-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-"
                + String.format("%02d", runs.size() + 1);
        Map<String, Object> created = run(id, "自定义评测 · " + dataset.get("name"), datasetId, "离线评测",
                "已完成", model, version, agent, LocalDateTime.now().format(TS), 560,
                metrics(recall, ndcg, citation, answer, 0.95, 0.96, 0.0),
                metrics(0.874, 0.808, 0.921, 0.861, 0.952, 0.955, 0.0),
                pass ? "PASS" : "FAIL", 42.6,
                pass ? "全部指标达到发布门禁，可进入灰度" : "存在指标低于门禁，已阻断发布");
        // 最新任务置顶，便于在榜单中优先展示
        runs.add(0, created);
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "EVAL_RUN",
                "eval_run", id, "创建评测：" + created.get("name"), "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return created;
    }

    /**
     * 评测榜单：按综合评分降序排列，并给出通过 / 未通过统计与门禁阈值说明。
     *
     * @return 含 rows（榜单）与 gate（统计）的视图
     */
    public Map<String, Object> leaderboard() {
        // 只纳入有明确门禁结论的跑批
        List<Map<String, Object>> rows = runs.stream()
                .filter(r -> "PASS".equals(r.get("gate")) || "FAIL".equals(r.get("gate")))
                .map(r -> of("id", r.get("id"), "name", r.get("name"), "agent", r.get("agent"),
                        "model", r.get("model"), "promptVersion", r.get("promptVersion"),
                        "score", score((Map<String, Object>) r.get("metrics")),
                        "gate", r.get("gate"), "cost", r.get("cost"), "startedAt", r.get("startedAt")))
                .sorted((a, b) -> Double.compare(((Number) b.get("score")).doubleValue(),
                        ((Number) a.get("score")).doubleValue()))
                .toList();
        return of("rows", rows, "gate", of("pass", rows.stream().filter(r -> "PASS".equals(r.get("gate"))).count(),
                "fail", rows.stream().filter(r -> "FAIL".equals(r.get("gate"))).count(),
                "threshold", "Recall@5 ≥ 0.85 · nDCG@10 ≥ 0.80 · 引用正确率 ≥ 0.90"));
    }

    /**
     * 计算综合评分：对各有效指标取算术平均后放大为百分制（保留 1 位小数），
     * 值为 0 的指标视为“不适用”并跳过。
     *
     * @param metrics 指标 Map
     * @return 0~100 的综合评分
     */
    private double score(Map<String, Object> metrics) {
        double[] values = {
                ((Number) metrics.getOrDefault("recall5", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("ndcg10", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("citationAccuracy", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("answerAccuracy", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("rubricConsistency", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("refusalPrecision", 0)).doubleValue(),
                ((Number) metrics.getOrDefault("injectionBlockRate", 0)).doubleValue()
        };
        double sum = 0;
        int count = 0;
        // 仅累计大于 0 的指标，避免“不适用维度”拉低均分
        for (double v : values) {
            if (v > 0) {
                sum += v;
                count++;
            }
        }
        return count == 0 ? 0 : Math.round(sum / count * 1000) / 10.0;
    }

    /**
     * 保留 3 位小数的四舍五入。
     *
     * @param v 原始值
     * @return 四舍五入后的值
     */
    private double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    /**
     * 发起评测的下拉选项：数据集、可用 chat 模型与 Prompt 版本。
     *
     * @return 选项视图
     */
    public Map<String, Object> options() {
        return of("datasets", datasets.stream().map(d -> of("id", d.get("id"), "name", d.get("name"),
                        "cases", d.get("cases"))).toList(),
                "models", catalog.models.stream().filter(m -> "chat".equals(m.get("type")))
                        .map(m -> of("id", m.get("id"), "name", m.get("name"))).toList(),
                "prompts", promptService.options());
    }
}
