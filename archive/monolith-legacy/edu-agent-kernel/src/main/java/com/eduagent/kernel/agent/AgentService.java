package com.eduagent.kernel.agent;

import com.eduagent.common.Ids;
import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.kernel.prompt.PromptService;
import com.eduagent.kernel.tool.ToolRegistryService;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.port.AuditPort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.eduagent.common.Maps.of;

/**
 * Agent Profile 管理与发布。
 * <p>
 * 在平台中的位置：Agent 生命周期的管理入口。基于 {@link PlatformCatalog} 的 agents 内存目录做
 * 增删改查，关联 {@link PromptService} 取提示词、{@link ToolRegistryService} 取工具详情，
 * 变更统一落 {@link AuditPort}。
 * 关键规则：发布时版本号 +1 并置为“已发布”；更新只允许白名单字段；
 * 新建 Agent 默认状态为“草稿”。
 */
@Service
public class AgentService {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PlatformCatalog catalog;
    private final PromptService promptService;
    private final ToolRegistryService tools;
    private final AuditPort auditPort;

    /**
     * 构造 Agent 管理服务。
     *
     * @param catalog       平台目录
     * @param promptService Prompt 中心
     * @param tools         工具网关
     * @param auditPort     审计端口
     */
    public AgentService(PlatformCatalog catalog, PromptService promptService,
                        ToolRegistryService tools, AuditPort auditPort) {
        this.catalog = catalog;
        this.promptService = promptService;
        this.tools = tools;
        this.auditPort = auditPort;
    }

    /**
     * 按关键词、场景与状态筛选 Agent。
     *
     * @param keyword 名称或描述关键词，空表示不过滤
     * @param scene   场景，空表示不过滤
     * @param status  状态，空表示不过滤
     * @return Agent 视图列表
     */
    public List<Map<String, Object>> list(String keyword, String scene, String status) {
        return catalog.agents.stream()
                // 关键词同时匹配名称与描述
                .filter(a -> keyword == null || keyword.isBlank()
                        || String.valueOf(a.get("name")).contains(keyword)
                        || String.valueOf(a.get("description")).contains(keyword))
                .filter(a -> scene == null || scene.isBlank() || scene.equals(a.get("scene")))
                .filter(a -> status == null || status.isBlank() || status.equals(a.get("status")))
                .map(this::view).toList();
    }

    /**
     * 将 Agent 配置补全为前端视图：模型名称 / 厂商、知识库名称、工具数量与 Prompt 名称。
     *
     * @param a Agent 原始配置
     * @return 补全后的视图
     */
    private Map<String, Object> view(Map<String, Object> a) {
        Map<String, Object> copy = new LinkedHashMap<>(a);
        // 补充模型展示信息（不存在则保持原样）
        catalog.model(String.valueOf(a.get("modelId"))).ifPresent(m -> {
            copy.put("modelName", m.get("name"));
            copy.put("vendor", m.get("vendor"));
            copy.put("deployment", m.get("deployment"));
        });
        // 知识库 ID → 中文名映射，未收录的 ID 原样返回
        copy.put("kbNames", ((List<?>) a.get("kbIds")).stream()
                .map(id -> switch (String.valueOf(id)) {
                    case "KB-01" -> "机电实训教材库";
                    case "KB-02" -> "虚拟仿真操作手册";
                    case "KB-03" -> "护理实训规范库";
                    case "KB-04" -> "危化品与实验室安全";
                    case "KB-05" -> "教务制度与流程";
                    default -> id;
                }).toList());
        copy.put("toolCount", ((List<?>) a.get("toolIds")).size());
        copy.put("promptName", promptService.options().stream()
                .filter(p -> a.get("promptId").equals(p.get("id")))
                .map(p -> p.get("name")).findFirst().orElse("-"));
        return copy;
    }

    /**
     * Agent 详情：在视图基础上补充模型信息、Prompt 详情、工具清单、护栏与版本记录。
     *
     * @param id Agent ID
     * @return Agent 详情
     * @throws IllegalArgumentException Agent 不存在时抛出
     */
    public Map<String, Object> detail(String id) {
        Map<String, Object> agent = catalog.agent(id)
                .orElseThrow(() -> new IllegalArgumentException("Agent 不存在: " + id));
        Map<String, Object> view = view(agent);
        view.put("modelInfo", catalog.model(String.valueOf(agent.get("modelId"))).orElse(null));
        view.put("prompt", promptService.detail(String.valueOf(agent.get("promptId"))));
        List<String> toolIds = new ArrayList<>();
        ((List<?>) agent.get("toolIds")).forEach(t -> toolIds.add(String.valueOf(t)));
        // 只返回该 Agent 实际绑定的工具详情
        view.put("tools", tools.allTools(null, null, null).stream()
                .filter(t -> toolIds.contains(t.get("name"))).toList());
        view.put("guardrails", List.of("提示注入检测", "PII 脱敏", "无引用拒答", "写操作 HITL"));
        // 版本记录：演示环境固定生成“上一版本 + 当前版本”两条
        view.put("versions", List.of(
                of("version", "v" + (Integer.parseInt(String.valueOf(agent.get("version")).substring(1)) - 1),
                        "status", "archived", "createdAt", "2026-10-30 10:20", "author", agent.get("owner"),
                        "note", "上一稳定版本"),
                of("version", agent.get("version"), "status", "active",
                        "createdAt", "2026-11-18 14:30", "author", agent.get("owner"),
                        "note", "当前线上版本")));
        return view;
    }

    /**
     * 更新 Agent 配置：只接受白名单字段，避免误改 ID、版本等关键属性。
     *
     * @param id       Agent ID
     * @param body     待更新字段
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 更新后的详情
     * @throws IllegalArgumentException Agent 不存在时抛出
     */
    public Map<String, Object> update(String id, Map<String, Object> body, String tenantId, String actor) {
        Map<String, Object> agent = catalog.agent(id)
                .orElseThrow(() -> new IllegalArgumentException("Agent 不存在: " + id));
        // 白名单字段：仅这些键允许被覆盖
        for (String key : List.of("name", "description", "modelId", "promptId", "temperature",
                "maxSteps", "kbIds", "toolIds", "status")) {
            if (body.containsKey(key)) {
                agent.put(key, body.get(key));
            }
        }
        agent.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "AGENT_UPDATE",
                "agent", id, "更新 Agent 配置：" + agent.get("name"), "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return detail(id);
    }

    /**
     * 新建 Agent：ID 按现有数量递增，默认“草稿”状态与保守的模型参数。
     *
     * @param body     请求体（可覆盖名称、场景、模型、Prompt、知识库、工具等）
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 新建 Agent 的详情
     */
    public Map<String, Object> create(Map<String, Object> body, String tenantId, String actor) {
        // ID 形如 AG-07，序号 = 当前数量 + 1
        String id = "AG-" + String.format("%02d", catalog.agents.size() + 1);
        Map<String, Object> agent = of(
                "id", id, "name", body.getOrDefault("name", "新 Agent"),
                "code", body.getOrDefault("code", "agent-" + id.toLowerCase()),
                "scene", body.getOrDefault("scene", "教学答疑"),
                "description", body.getOrDefault("description", "新建 Agent，请补充场景说明。"),
                "modelId", body.getOrDefault("modelId", "qwen2.5-72b-instruct"),
                "promptId", body.getOrDefault("promptId", "P-01"),
                "kbIds", body.getOrDefault("kbIds", List.of("KB-01")),
                "toolIds", body.getOrDefault("toolIds", List.of("knowledge.search")),
                // 新建默认草稿、v1，运行指标清零，temperature 取保守的 0.3
                "status", "草稿", "version", "v1", "owner", actor, "temperature", 0.3, "maxSteps", 6,
                "todaySessions", 0, "satisfaction", 0.0, "citationCoverage", 0.0, "avgLatencyMs", 0,
                "tags", body.getOrDefault("tags", List.of("新建")),
                "updatedAt", LocalDateTime.now().format(TS));
        catalog.agents.add(agent);
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "AGENT_CREATE",
                "agent", id, "创建 Agent：" + agent.get("name"), "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return detail(id);
    }

    /**
     * 发布 Agent：状态置为“已发布”，版本号 +1（v12 → v13），并落审计。
     *
     * @param id       Agent ID
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 发布后的详情
     * @throws IllegalArgumentException Agent 不存在时抛出
     */
    public Map<String, Object> publish(String id, String tenantId, String actor) {
        Map<String, Object> agent = catalog.agent(id)
                .orElseThrow(() -> new IllegalArgumentException("Agent 不存在: " + id));
        agent.put("status", "已发布");
        // 版本号格式为 vN，去掉前缀 v 后自增
        String current = String.valueOf(agent.get("version"));
        int next = Integer.parseInt(current.substring(1)) + 1;
        agent.put("version", "v" + next);
        agent.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "AGENT_PUBLISH",
                "agent", id, "发布 Agent：" + agent.get("name") + " v" + next, "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return detail(id);
    }

    /**
     * Agent 运营统计：总数、已发布 / 灰度 / 草稿数量、今日会话量与平均满意度。
     *
     * @return 统计指标 Map
     */
    public Map<String, Object> stats() {
        long published = catalog.agents.stream().filter(a -> "已发布".equals(a.get("status"))).count();
        long gray = catalog.agents.stream().filter(a -> "灰度中".equals(a.get("status"))).count();
        long sessions = catalog.agents.stream()
                .mapToLong(a -> ((Number) a.get("todaySessions")).longValue()).sum();
        double satisfaction = catalog.agents.stream()
                .mapToDouble(a -> ((Number) a.get("satisfaction")).doubleValue()).average().orElse(0);
        return of("total", catalog.agents.size(), "published", published, "gray", gray,
                "draft", catalog.agents.size() - published - gray, "sessionsToday", sessions,
                "satisfaction", Math.round(satisfaction * 10) / 10.0);
    }
}
