package com.eduagent.module.govern.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.agent.controller.admin.vo.PromptOptionRespVO;
import com.eduagent.module.agent.service.PromptService;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.dal.dataobject.EvalRunDO;
import com.eduagent.module.govern.dal.dataobject.EvalTaskDO;
import com.eduagent.module.govern.enums.EvalGateEnum;
import com.eduagent.module.govern.manager.EvalManager;
import com.eduagent.module.govern.manager.TraceStepQueryManager;
import com.eduagent.module.govern.manager.UsageRecordManager;
import com.eduagent.module.govern.service.AuditService;
import com.eduagent.module.govern.service.EvalService;
import com.eduagent.module.govern.service.EventService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 评测中心服务实现：运行评测时读取真实运行时指标计算得分并持久化。
 *
 * <p>评分口径（不使用随机数）：</p>
 * <ul>
 *   <li>答案准确率：agent-api 5 分钟真实成功率；</li>
 *   <li>召回@5 / NDCG@10：RAG 检索组件真实成功率（无检索调用则为 0）；</li>
 *   <li>引用精确率：安全护栏真实通过率；</li>
 *   <li>延迟 P95：模型网关 P95（无数据回退 agent-api P95）；</li>
 *   <li>成本/千次：当日 usage_record 总成本 / 调用次数 × 1000；</li>
 *   <li>注入拦截率：以安全护栏真实通过率作为拦截能力代理；错误率取 agent-api 真实错误率；</li>
 *   <li>无任何真实调用时综合分为 0，而不是伪造一条曲线。</li>
 * </ul>
 */
@Service
public class EvalServiceImpl implements EvalService {

    /** 时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 评测管理器。 */
    private final EvalManager evalManager;
    /** 用量记录管理器。 */
    private final UsageRecordManager usageRecordManager;
    /** 轨迹步骤查询管理器。 */
    private final TraceStepQueryManager traceStepQueryManager;
    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;
    /** Prompt 服务。 */
    private final PromptService promptService;
    /** 审计服务。 */
    private final AuditService auditService;
    /** 事件服务。 */
    private final EventService eventService;

    /**
     * 构造函数。
     *
     * @param evalManager           评测管理器
     * @param usageRecordManager    用量记录管理器
     * @param traceStepQueryManager 轨迹步骤查询管理器
     * @param metrics               运行时指标注册表
     * @param promptService         Prompt 服务
     * @param auditService          审计服务
     * @param eventService          事件服务
     */
    public EvalServiceImpl(EvalManager evalManager, UsageRecordManager usageRecordManager,
                           TraceStepQueryManager traceStepQueryManager,
                           RuntimeMetricsRegistry metrics, PromptService promptService,
                           AuditService auditService, EventService eventService) {
        this.evalManager = evalManager;
        this.usageRecordManager = usageRecordManager;
        this.traceStepQueryManager = traceStepQueryManager;
        this.metrics = metrics;
        this.promptService = promptService;
        this.auditService = auditService;
        this.eventService = eventService;
    }

    /**
     * 查询评测数据集。
     *
     * @return 数据集列表
     */
    @Override
    public List<Map<String, Object>> datasets() {
        return evalManager.listDatasets()
                .stream().map(GovernConvert::taskToMap).toList();
    }

    /**
     * 查询评测运行列表（不含用例）。
     *
     * @return 运行列表
     */
    @Override
    public List<Map<String, Object>> runs() {
        return evalManager.listRuns()
                .stream().map(run -> GovernConvert.runToMap(run, false)).toList();
    }

    /**
     * 查询运行详情（含用例）。
     *
     * @param id 运行 ID
     * @return 运行详情
     */
    @Override
    public Map<String, Object> runDetail(String id) {
        EvalRunDO run = evalManager.findRun(id);
        if (run == null) {
            throw new IllegalArgumentException("评测运行不存在: " + id);
        }
        return GovernConvert.runToMap(run, true);
    }

    /**
     * 发起评测：读取真实指标计算得分、门禁并持久化。
     *
     * @param body     请求体
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建运行
     */
    @Override
    public Map<String, Object> createRun(Map<String, Object> body, String tenantId, String actor) {
        long start = System.currentTimeMillis();
        String datasetId = string(body.get("datasetId"));
        if (datasetId == null) {
            datasetId = string(body.get("taskId"));
        }
        if (datasetId == null) {
            throw new IllegalArgumentException("datasetId 不能为空");
        }
        EvalTaskDO task = evalManager.findDataset(datasetId);
        if (task == null) {
            throw new IllegalArgumentException("评测数据集不存在: " + datasetId);
        }
        String model = defaultValue(string(body.get("model")), "qwen2.5-72b-instruct");
        String promptVersion = defaultValue(string(body.get("promptVersion")), "-");
        String agent = defaultValue(string(body.get("agent")), "教学 Agent");

        RuntimeMetricsRegistry.ComponentSnapshot api = metrics.snapshot("http.server");
        RuntimeMetricsRegistry.ComponentSnapshot modelSnapshot = metrics.snapshot("model-gateway");
        RuntimeMetricsRegistry.ComponentSnapshot rag = metrics.snapshot("rag");
        RuntimeMetricsRegistry.ComponentSnapshot guardrail = metrics.snapshot("guardrail");

        double successRate = api.calls() == 0 ? 0.0 : round2(100.0 - api.errorRate());
        double retrievalRate = rag.calls() == 0 ? 0.0 : round2(100.0 - rag.errorRate());
        double guardRate = guardrail.calls() == 0 ? 0.0 : round2(100.0 - guardrail.errorRate());
        long p95 = modelSnapshot.p95Millis() > 0 ? modelSnapshot.p95Millis() : api.p95Millis();
        double errorRate = round2(api.calls() == 0 ? 0.0 : api.errorRate());
        double costPer1k = costPerThousand(api.calls());

        Map<String, Object> metricsMap = new LinkedHashMap<>();
        // 旧前端雷达图与详情页要求六项核心指标为 0~1 小数
        metricsMap.put("answerAccuracy", round3(successRate / 100.0));
        metricsMap.put("recall5", round3(retrievalRate / 100.0));
        metricsMap.put("ndcg10", round3(retrievalRate / 100.0));
        metricsMap.put("citationAccuracy", round3(guardRate / 100.0));
        metricsMap.put("refusalPrecision", round3(guardRate / 100.0));
        // 平台未单独记录“拦截次数”，以护栏真实通过率作为安全拦截能力代理指标
        metricsMap.put("injectionBlockRate", round3(guardRate / 100.0));
        metricsMap.put("rubricConsistency", round3(successRate / 100.0));
        metricsMap.put("latencyP95", p95);
        metricsMap.put("costPer1k", costPer1k);
        metricsMap.put("errorRate", errorRate);
        metricsMap.put("samples", api.calls());

        EvalRunDO previous = evalManager.findLatestRun(datasetId);
        Map<String, Object> baseline = previous == null ? zeroBaseline(metricsMap)
                : GovernConvert.parseMap(previous.getMetrics());
        Map<String, Object> delta = delta(metricsMap, baseline);
        List<Map<String, Object>> gateRules = gateRules(metricsMap);
        boolean passed = gateRules.stream().allMatch(rule -> Boolean.TRUE.equals(rule.get("pass")));
        double score = overallScore(metricsMap);

        EvalRunDO run = new EvalRunDO();
        run.setId(Ids.of("RUN"));
        run.setTaskId(task.getId());
        run.setName(defaultValue(string(body.get("name")),
                task.getName() + " · " + LocalDate.now()));
        run.setDatasetId(task.getId());
        run.setDatasetName(task.getName());
        run.setType(task.getType());
        run.setStatus(passed ? "已完成" : "未通过");
        run.setModel(model);
        run.setPromptVersion(promptVersion);
        run.setAgent(agent);
        run.setStartedAt(LocalDateTime.now().format(TS));
        run.setDurationSec((int) Math.max(1, (System.currentTimeMillis() - start) / 1000));
        run.setMetrics(GovernConvert.json(metricsMap));
        run.setBaseline(GovernConvert.json(baseline));
        run.setDelta(GovernConvert.json(delta));
        run.setGate(passed ? EvalGateEnum.PASS.getValue() : EvalGateEnum.FAIL.getValue());
        // 本次评测成本估算：真实千次成本 × 近 5 分钟调用量
        run.setCost(round2(costPer1k * api.calls() / 1000.0));
        run.setConclusion(conclusion(metricsMap, passed));
        run.setOwner(actor);
        run.setCaseCount(task.getCases() == null ? 0 : task.getCases());
        run.setProgress(100);
        run.setGateRules(GovernConvert.json(gateRuleTexts(gateRules)));
        run.setCases(GovernConvert.json(traceCases()));
        run.setTenantId(tenantId);
        run.setCreatedAt(LocalDateTime.now().format(TS));
        evalManager.createRun(run);

        auditService.record(tenantId, actor, "算法工程师", "EVAL_RUN", "eval_run", run.getId(),
                "发起评测：" + task.getName() + "，综合分 " + score + "，门禁 "
                        + run.getGate(), "-", "成功");
        eventService.publish(tenantId, "govern.eval.completed", "EVAL_COMPLETED",
                Map.of("runId", run.getId(), "datasetId", task.getId(), "gate", run.getGate(),
                        "score", score));
        Map<String, Object> result = GovernConvert.runToMap(run, true);
        result.put("score", score);
        return result;
    }

    /**
     * 查询发布门禁榜单。
     *
     * @return 榜单
     */
    @Override
    public Map<String, Object> leaderboard() {
        List<EvalRunDO> runs = evalManager.listRunsByCreatedAtDesc();
        List<Map<String, Object>> rows = new ArrayList<>();
        int pass = 0;
        for (EvalRunDO run : runs) {
            Map<String, Object> metricsMap = GovernConvert.parseMap(run.getMetrics());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", run.getId());
            row.put("name", run.getName());
            row.put("agent", run.getAgent());
            row.put("dataset", run.getDatasetName());
            row.put("datasetName", run.getDatasetName());
            row.put("model", run.getModel());
            row.put("promptVersion", run.getPromptVersion());
            row.put("score", overallScore(metricsMap));
            row.put("successRate", round2(value(metricsMap.get("answerAccuracy")) * 100.0));
            row.put("latency", metricsMap.getOrDefault("latencyP95", 0L));
            row.put("cost", run.getCost());
            row.put("startedAt", run.getStartedAt());
            row.put("gate", run.getGate());
            row.put("owner", run.getOwner());
            row.put("time", run.getCreatedAt());
            rows.add(row);
            if (EvalGateEnum.PASS.getValue().equals(run.getGate())) {
                pass++;
            }
        }
        rows.sort((a, b) -> Double.compare(((Number) b.get("score")).doubleValue(),
                ((Number) a.get("score")).doubleValue()));
        Map<String, Object> gates = new LinkedHashMap<>();
        gates.put("total", runs.size());
        gates.put("pass", pass);
        gates.put("fail", runs.size() - pass);
        gates.put("threshold", "答案准确率 ≥85% · 召回@5 ≥80% · P95 ≤2000ms · 错误率 ≤5%");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("gate", gates);
        return result;
    }

    /**
     * 查询发起评测的选项。
     *
     * @return 数据集 / 模型 / Prompt
     */
    @Override
    public Map<String, Object> options() {
        Set<String> modelIds = new LinkedHashSet<>();
        usageRecordManager.listUsedModels()
                .forEach(row -> {
                    if (row.getModel() != null) {
                        modelIds.add(row.getModel());
                    }
                });
        if (modelIds.isEmpty()) {
            modelIds.addAll(List.of("qwen2.5-72b-instruct", "qwen2.5-32b-instruct",
                    "deepseek-v3", "gpt-4.1-mini"));
        }
        List<Map<String, Object>> models = modelIds.stream().map(id -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", id);
            row.put("name", GovernConvert.modelName(id));
            row.put("vendor", GovernConvert.modelVendor(id));
            return row;
        }).toList();
        List<Map<String, Object>> prompts = promptService.options().stream().map(option -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", option.id());
            row.put("name", option.name());
            row.put("currentVersion", option.currentVersion());
            return row;
        }).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datasets", datasets());
        result.put("models", models);
        result.put("prompts", prompts);
        return result;
    }

    /**
     * 组装门禁规则。
     *
     * @param metricsMap 指标
     * @return 规则列表
     */
    private List<Map<String, Object>> gateRules(Map<String, Object> metricsMap) {
        List<Map<String, Object>> rules = new ArrayList<>();
        rules.add(rule("answerAccuracy", "答案准确率", 0.85, "gte", metricsMap.get("answerAccuracy")));
        rules.add(rule("recall5", "召回@5", 0.80, "gte", metricsMap.get("recall5")));
        rules.add(rule("ndcg10", "NDCG@10", 0.75, "gte", metricsMap.get("ndcg10")));
        rules.add(rule("citationAccuracy", "引用正确率", 0.85, "gte", metricsMap.get("citationAccuracy")));
        rules.add(rule("latencyP95", "P95 延迟", 2000.0, "lte", metricsMap.get("latencyP95")));
        rules.add(rule("costPer1k", "千次成本", 0.03, "lte", metricsMap.get("costPer1k")));
        rules.add(rule("injectionBlockRate", "注入拦截率", 0.90, "gte", metricsMap.get("injectionBlockRate")));
        rules.add(rule("errorRate", "错误率", 5.0, "lte", metricsMap.get("errorRate")));
        return rules;
    }

    /**
     * 构造单条门禁规则。
     *
     * @param key       指标键
     * @param label     指标名称
     * @param threshold 阈值
     * @param direction gte / lte
     * @param actual    实际值
     * @return 规则
     */
    private Map<String, Object> rule(String key, String label, double threshold, String direction, Object actual) {
        double value = actual instanceof Number n ? n.doubleValue() : 0.0;
        boolean pass = "gte".equals(direction) ? value >= threshold : value <= threshold;
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("key", key);
        rule.put("label", label);
        rule.put("threshold", threshold);
        rule.put("actual", value);
        rule.put("pass", pass);
        rule.put("direction", direction);
        return rule;
    }

    /**
     * 计算综合分：各维度归一化后求平均；无流量返回 0。
     *
     * @param metricsMap 指标
     * @return 综合分
     */
    private double overallScore(Map<String, Object> metricsMap) {
        double samples = value(metricsMap.get("samples"));
        if (samples <= 0) {
            return 0.0;
        }
        double answer = value(metricsMap.get("answerAccuracy")) * 100.0;
        double recall = value(metricsMap.get("recall5")) * 100.0;
        double ndcg = value(metricsMap.get("ndcg10")) * 100.0;
        double citation = value(metricsMap.get("citationAccuracy")) * 100.0;
        double p95 = value(metricsMap.get("latencyP95"));
        double cost = value(metricsMap.get("costPer1k"));
        double injection = value(metricsMap.get("injectionBlockRate")) * 100.0;
        double error = value(metricsMap.get("errorRate"));
        double latencyScore = clamp(100.0 - p95 / 2000.0 * 100.0);
        double costScore = clamp(100.0 - cost / 0.03 * 100.0);
        double errorScore = clamp(100.0 - error);
        double sum = answer + recall + ndcg + citation + latencyScore + costScore + injection + errorScore;
        return round2(sum / 8.0);
    }

    /**
     * 构造零基线（无历史运行时的基线），保证 delta 计算稳定。
     *
     * @param metricsMap 当前指标
     * @return 全 0 基线
     */
    private Map<String, Object> zeroBaseline(Map<String, Object> metricsMap) {
        Map<String, Object> baseline = new LinkedHashMap<>();
        metricsMap.keySet().forEach(key -> baseline.put(key, 0));
        return baseline;
    }

    /**
     * 计算指标差值。
     *
     * @param current  当前
     * @param baseline 基线
     * @return 差值
     */
    private Map<String, Object> delta(Map<String, Object> current, Map<String, Object> baseline) {
        Map<String, Object> delta = new LinkedHashMap<>();
        current.forEach((key, value) -> {
            if (value instanceof Number n) {
                delta.put(key, round2(n.doubleValue() - value(baseline.get(key))));
            }
        });
        return delta;
    }

    /**
     * 构造真实轨迹样例用例（字段与旧版用例结构保持一致）。
     *
     * @return 用例列表
     */
    private List<Map<String, Object>> traceCases() {
        List<TraceStepDO> steps = traceStepQueryManager.listRecentByType("LLM", 5);
        List<Map<String, Object>> cases = new ArrayList<>();
        for (TraceStepDO step : steps) {
            boolean success = "success".equals(step.getStatus());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", step.getId());
            row.put("question", step.getName());
            row.put("expected", "-");
            row.put("actual", step.getOutput() == null ? "-" : abbreviate(step.getOutput()));
            row.put("score", success ? 1.0 : 0.0);
            row.put("latencyMs", step.getDurationMs() == null ? 0 : step.getDurationMs());
            row.put("tokens", 0);
            row.put("status", success ? "通过" : "失败");
            row.put("gate", success ? "PASS" : "FAIL");
            cases.add(row);
        }
        return cases;
    }

    /**
     * 把门禁规则对象转换为旧版字符串数组，保证前端 chip 列表直接可读。
     *
     * @param rules 规则对象
     * @return 规则文案
     */
    private List<String> gateRuleTexts(List<Map<String, Object>> rules) {
        List<String> texts = new ArrayList<>();
        for (Map<String, Object> rule : rules) {
            String symbol = "gte".equals(rule.get("direction")) ? "≥" : "≤";
            texts.add(rule.get("label") + " " + symbol + " " + rule.get("threshold")
                    + "（实际 " + rule.get("actual") + "，" + (Boolean.TRUE.equals(rule.get("pass"))
                    ? "通过" : "未通过") + "）");
        }
        return texts;
    }

    /**
     * 计算千次调用成本（元）。
     *
     * @param calls 近 5 分钟真实调用数
     * @return 元/千次；无用量时 0
     */
    private double costPerThousand(long calls) {
        String today = LocalDate.now().toString();
        List<UsageRecordDO> records = usageRecordManager.listSince(null, today);
        if (records.isEmpty()) {
            return 0.0;
        }
        long micros = records.stream().mapToLong(r -> r.getCostMicros() == null ? 0 : r.getCostMicros()).sum();
        long count = Math.max(1, records.size());
        double perCallMicros = micros * 1.0 / count;
        return round2(perCallMicros * 1000.0 / 1_000_000.0);
    }

    /**
     * 构造结论文案。
     *
     * @param metricsMap 指标
     * @param passed     是否通过门禁
     * @return 结论
     */
    private String conclusion(Map<String, Object> metricsMap, boolean passed) {
        return "基于近 5 分钟真实运行时指标：成功率 "
                + round2(value(metricsMap.get("answerAccuracy")) * 100.0)
                + "%，P95 " + metricsMap.get("latencyP95") + "ms，错误率 "
                + metricsMap.get("errorRate") + "%，千次成本 " + metricsMap.get("costPer1k")
                + " 元。门禁" + (passed ? "通过，可进入灰度。" : "未通过，已阻断发布。");
    }

    /**
     * 截断长文本。
     *
     * @param text 文本
     * @return 截断结果
     */
    private String abbreviate(String text) {
        return text.length() <= 120 ? text : text.substring(0, 117) + "...";
    }

    /**
     * 取数字值。
     *
     * @param value 值
     * @return double
     */
    private double value(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }

    /**
     * 取字符串值。
     *
     * @param value 值
     * @return 字符串；空白返回 null
     */
    private String string(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * 默认值。
     *
     * @param value        原值
     * @param defaultValue 默认值
     * @return 最终值
     */
    private String defaultValue(String value, String defaultValue) {
        return value == null ? defaultValue : value;
    }

    /**
     * 夹取 0~100。
     *
     * @param value 原值
     * @return 夹取结果
     */
    private double clamp(double value) {
        return Math.max(0.0, Math.min(100.0, value));
    }

    /**
     * 保留两位小数。
     *
     * @param value 原值
     * @return 两位小数
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * 保留三位小数（0~1 指标展示）。
     *
     * @param value 原值
     * @return 三位小数
     */
    private double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
