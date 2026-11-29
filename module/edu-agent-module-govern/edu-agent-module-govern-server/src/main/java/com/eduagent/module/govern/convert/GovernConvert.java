package com.eduagent.module.govern.convert;

import com.eduagent.module.govern.dal.dataobject.AuditLogDO;
import com.eduagent.module.govern.dal.dataobject.EvalRunDO;
import com.eduagent.module.govern.dal.dataobject.EvalTaskDO;
import com.eduagent.module.govern.dal.dataobject.EventLogDO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 治理模块数据转换工具：数据对象 → 旧版接口 JSON 结构。
 *
 * <p>旧前端对字段名有强依赖，因此所有转换均使用 {@link LinkedHashMap} 显式指定字段，
 * 不依赖序列化器的命名策略，保证接口字段顺序与旧版一致。</p>
 */
public final class GovernConvert {

    /** 共享的 JSON 序列化器，仅用于 JSON 字符串与对象互转。 */
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** 模型展示名映射：未登记时回退模型 ID。 */
    private static final Map<String, String> MODEL_NAMES = Map.of(
            "qwen2.5-72b-instruct", "Qwen2.5-72B",
            "qwen2.5-32b-instruct", "Qwen2.5-32B",
            "deepseek-v3", "DeepSeek V3",
            "gpt-4.1-mini", "GPT-4.1 mini");

    /** 模型厂商映射：未登记时回退“未知供应商”。 */
    private static final Map<String, String> MODEL_VENDORS = Map.of(
            "qwen2.5-72b-instruct", "阿里云",
            "qwen2.5-32b-instruct", "阿里云",
            "deepseek-v3", "深度求索",
            "gpt-4.1-mini", "Azure OpenAI");

    /**
     * 私有构造函数，禁止实例化。
     */
    private GovernConvert() {
    }

    /**
     * 对象序列化为 JSON 字符串。
     *
     * @param value 任意对象
     * @return JSON 字符串；序列化失败返回 "{}"
     */
    public static String json(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * JSON 字符串解析为 Map。
     *
     * @param text JSON 对象字符串
     * @return Map；为空或解析失败返回空 Map
     */
    public static Map<String, Object> parseMap(String text) {
        if (text == null || text.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return JSON.readValue(text, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    /**
     * JSON 字符串解析为 List。
     *
     * @param text JSON 数组字符串
     * @return List；为空或解析失败返回空列表
     */
    public static List<Object> parseList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        try {
            return JSON.readValue(text, new TypeReference<List<Object>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 事件负载解析：JSON 对象/数组还原为结构化数据，其余按纯文本返回。
     *
     * @param payload 负载字符串
     * @return 结构化负载或原始字符串
     */
    public static Object parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        String trimmed = payload.trim();
        if ((trimmed.startsWith("{") && trimmed.endsWith("}"))
                || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            try {
                return JSON.readValue(trimmed, Object.class);
            } catch (Exception e) {
                return payload;
            }
        }
        return payload;
    }

    /**
     * 评测任务定义转旧版数据集 JSON。
     *
     * @param task 评测任务定义
     * @return 数据集视图
     */
    public static Map<String, Object> taskToMap(EvalTaskDO task) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", task.getId());
        row.put("name", task.getName());
        row.put("type", task.getType());
        row.put("cases", task.getCases() == null ? 0 : task.getCases());
        row.put("version", task.getVersion());
        row.put("owner", task.getOwner());
        row.put("updatedAt", task.getCreatedAt());
        row.put("description", task.getDescription());
        row.put("dimensions", parseList(task.getDimensions()));
        row.put("labels", parseList(task.getLabels()));
        row.put("status", task.getStatus());
        row.put("difficulty", parseMap(task.getDifficulty()));
        return row;
    }

    /**
     * 评测运行结果转旧版 JSON。
     *
     * @param run         运行结果
     * @param withCases   是否携带逐条用例
     * @return 运行视图
     */
    public static Map<String, Object> runToMap(EvalRunDO run, boolean withCases) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", run.getId());
        row.put("name", run.getName());
        row.put("datasetId", run.getDatasetId());
        row.put("datasetName", run.getDatasetName());
        row.put("type", run.getType());
        row.put("status", run.getStatus());
        row.put("model", run.getModel());
        row.put("promptVersion", run.getPromptVersion());
        row.put("agent", run.getAgent());
        row.put("startedAt", run.getStartedAt());
        row.put("durationSec", run.getDurationSec());
        row.put("metrics", parseMap(run.getMetrics()));
        row.put("baseline", parseMap(run.getBaseline()));
        row.put("delta", parseMap(run.getDelta()));
        row.put("gate", run.getGate());
        row.put("cost", run.getCost());
        row.put("conclusion", run.getConclusion());
        row.put("owner", run.getOwner());
        row.put("caseCount", run.getCaseCount());
        row.put("progress", run.getProgress());
        row.put("gateRules", parseList(run.getGateRules()));
        if (withCases) {
            row.put("cases", parseList(run.getCases()));
        }
        return row;
    }

    /**
     * 审计日志转旧版 JSON。
     *
     * @param log 审计记录
     * @return 审计视图
     */
    public static Map<String, Object> auditToMap(AuditLogDO log) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", log.getId());
        row.put("tenantId", log.getTenantId());
        row.put("actor", log.getActor());
        row.put("actorRole", log.getActorRole());
        row.put("action", log.getAction());
        row.put("resource", log.getResource());
        row.put("resourceId", log.getResourceId());
        row.put("detail", log.getDetail());
        row.put("ip", log.getIp());
        row.put("result", log.getResult());
        row.put("createdAt", log.getCreatedAt());
        return row;
    }

    /**
     * 事件日志转旧版 JSON。
     *
     * @param event 事件记录
     * @return 事件视图
     */
    public static Map<String, Object> eventToMap(EventLogDO event) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", event.getId());
        row.put("topic", event.getTopic());
        row.put("type", event.getType());
        row.put("payload", parsePayload(event.getPayload()));
        row.put("publishedAt", event.getPublishedAt());
        return row;
    }

    /**
     * 微元转元，保留两位小数。
     *
     * @param micros 微元
     * @return 元
     */
    public static double microToYuan(long micros) {
        return Math.round(micros / 10000.0) / 100.0;
    }

    /**
     * 获取模型展示名。
     *
     * @param model 模型 ID
     * @return 展示名
     */
    public static String modelName(String model) {
        return model == null ? "-" : MODEL_NAMES.getOrDefault(model, model);
    }

    /**
     * 获取模型厂商。
     *
     * @param model 模型 ID
     * @return 厂商
     */
    public static String modelVendor(String model) {
        return model == null ? "-" : MODEL_VENDORS.getOrDefault(model, "-");
    }

    /**
     * 保留两位小数。
     *
     * @param value 原始值
     * @return 两位小数
     */
    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * 保留一位小数。
     *
     * @param value 原始值
     * @return 一位小数
     */
    public static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
