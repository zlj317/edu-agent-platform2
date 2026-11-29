package com.eduagent.module.agent.service.impl;

import com.eduagent.module.agent.controller.admin.vo.AgentCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentStatsRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.AgentVersionVO;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.convert.AgentConvert;
import com.eduagent.module.agent.convert.ConvertSupport;
import com.eduagent.module.agent.dal.dataobject.AgentDO;
import com.eduagent.module.agent.enums.AgentStatusEnum;
import com.eduagent.module.agent.enums.KnowledgeBaseEnum;
import com.eduagent.module.agent.manager.AgentManager;
import com.eduagent.module.agent.manager.CatalogManager;
import com.eduagent.module.agent.service.AgentService;
import com.eduagent.module.agent.service.PromptService;
import com.eduagent.module.agent.service.ToolService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Agent 管理服务实现：Agent 配置真实落 MySQL，展示信息按需关联模型、Prompt 与工具。
 *
 * <p>关键规则与旧实现一致：新建默认草稿 / v1 与保守参数；更新只允许白名单字段；
 * 发布时状态置为已发布且版本号 +1。</p>
 */
@Service
public class AgentServiceImpl implements AgentService {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 固定护栏策略。 */
    private static final List<String> GUARDRAILS =
            List.of("提示注入检测", "PII 脱敏", "无引用拒答", "写操作 HITL");

    /** Agent 管理器。 */
    private final AgentManager agentManager;

    /** Prompt 服务。 */
    private final PromptService promptService;

    /** 工具服务。 */
    private final ToolService toolService;

    /** 平台目录管理器。 */
    private final CatalogManager catalogManager;

    /**
     * 构造函数，注入管理器与服务。
     *
     * @param agentManager   Agent 管理器
     * @param promptService  Prompt 服务
     * @param toolService    工具服务
     * @param catalogManager 平台目录管理器
     */
    public AgentServiceImpl(AgentManager agentManager, PromptService promptService,
                            ToolService toolService, CatalogManager catalogManager) {
        this.agentManager = agentManager;
        this.promptService = promptService;
        this.toolService = toolService;
        this.catalogManager = catalogManager;
    }

    /**
     * 按关键词、场景与状态筛选 Agent。
     *
     * @param keyword 名称或描述关键词
     * @param scene   场景
     * @param status  状态
     * @return Agent 列表
     */
    @Override
    public List<AgentRespVO> list(String keyword, String scene, String status) {
        Map<String, String> promptNames = promptNames();
        return agentManager.listAll().stream()
                .filter(a -> keyword == null || keyword.isBlank()
                        || String.valueOf(a.getName()).contains(keyword)
                        || String.valueOf(a.getDescription()).contains(keyword))
                .filter(a -> scene == null || scene.isBlank() || scene.equals(a.getScene()))
                .filter(a -> status == null || status.isBlank() || status.equals(a.getStatus()))
                .map(a -> toListView(a, promptNames))
                .toList();
    }

    /**
     * Agent 运营统计：数据库聚合总数、状态分布、今日会话与平均满意度。
     *
     * @return 统计指标
     */
    @Override
    public AgentStatsRespVO stats() {
        List<AgentDO> agents = agentManager.listAll();
        long published = agents.stream().filter(a -> AgentStatusEnum.PUBLISHED.getLabel().equals(a.getStatus()))
                .count();
        long gray = agents.stream().filter(a -> AgentStatusEnum.GRAY.getLabel().equals(a.getStatus())).count();
        long sessions = agents.stream()
                .mapToLong(a -> a.getTodaySessions() == null ? 0L : a.getTodaySessions())
                .sum();
        double satisfaction = agents.stream()
                .mapToDouble(a -> a.getSatisfaction() == null ? 0.0 : a.getSatisfaction())
                .average().orElse(0);
        return new AgentStatsRespVO(agents.size(), published, gray, agents.size() - published - gray,
                sessions, Math.round(satisfaction * 10) / 10.0);
    }

    /**
     * 查询 Agent 详情：补充模型信息、Prompt 详情、工具清单、护栏与版本记录。
     *
     * @param id Agent ID
     * @return Agent 详情
     */
    @Override
    public AgentRespVO detail(String id) {
        AgentDO agent = agentManager.findRequired(id);
        AgentRespVO base = toListView(agent, promptNames());
        ModelRespVO modelInfo = catalogManager.getModel(agent.getModelId());
        PromptRespVO prompt = promptService.detail(agent.getPromptId());
        List<ToolRespVO> tools = toolService.toolsByNames(ConvertSupport.split(agent.getToolIds()), null);
        return AgentConvert.withDetail(base, modelInfo, prompt, tools, GUARDRAILS, versionsOf(agent));
    }

    /**
     * 查询指定 Agent 在某角色下可用的工具。
     *
     * @param id   Agent ID
     * @param role 当前角色
     * @return 可用工具列表；Agent 不存在时返回空列表
     */
    @Override
    public List<ToolRespVO> agentTools(String id, String role) {
        AgentDO agent = agentManager.findById(id);
        if (agent == null) {
            return List.of();
        }
        return toolService.toolsByNames(ConvertSupport.split(agent.getToolIds()), role);
    }

    /**
     * 新建 Agent：ID 按现有最大序号递增，默认草稿状态与保守模型参数。
     *
     * @param req      请求参数
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建 Agent 详情
     */
    @Override
    public AgentRespVO create(AgentCreateReqVO req, String tenantId, String actor) {
        String id = nextAgentId();
        List<String> kbIds = req != null && req.kbIds() != null ? req.kbIds() : List.of("KB-01");
        List<String> toolIds = req != null && req.toolIds() != null
                ? req.toolIds() : List.of("knowledge.search");
        List<String> tags = req != null && req.tags() != null ? req.tags() : List.of("新建");
        AgentDO agent = new AgentDO();
        agent.setId(id);
        agent.setName(req == null || req.name() == null ? "新 Agent" : req.name());
        agent.setCode(req == null || req.code() == null ? "agent-" + id.toLowerCase() : req.code());
        agent.setScene(req == null || req.scene() == null ? "教学答疑" : req.scene());
        agent.setDescription(req == null || req.description() == null
                ? "新建 Agent，请补充场景说明。" : req.description());
        agent.setModelId(req == null || req.modelId() == null ? "qwen2.5-72b-instruct" : req.modelId());
        agent.setPromptId(req == null || req.promptId() == null ? "P-01" : req.promptId());
        agent.setKbIds(ConvertSupport.join(kbIds));
        agent.setKbNames(ConvertSupport.join(kbIds.stream().map(KnowledgeBaseEnum::nameOf).toList()));
        agent.setToolIds(ConvertSupport.join(toolIds));
        // 新建默认草稿、v1，运行指标清零，temperature 取保守的 0.3
        agent.setStatus(AgentStatusEnum.DRAFT.getLabel());
        agent.setVersion("v1");
        agent.setOwner(actor);
        agent.setTemperature(0.3);
        agent.setMaxSteps(6);
        agent.setTodaySessions(0);
        agent.setSatisfaction(0.0);
        agent.setCitationCoverage(0.0);
        agent.setAvgLatencyMs(0);
        agent.setTags(ConvertSupport.join(tags));
        agent.setUpdatedAt(LocalDateTime.now().format(TS));
        agent.setCreator(actor);
        agent.setUpdater(actor);
        agentManager.insert(agent);
        return detail(id);
    }

    /**
     * 更新 Agent 白名单字段并落库。
     *
     * @param id       Agent ID
     * @param req      请求参数
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的 Agent 详情
     */
    @Override
    public AgentRespVO update(String id, AgentUpdateReqVO req, String tenantId, String actor) {
        AgentDO agent = agentManager.findRequired(id);
        // 白名单字段：仅 request 中非 null 的键允许被覆盖
        if (req.name() != null) {
            agent.setName(req.name());
        }
        if (req.description() != null) {
            agent.setDescription(req.description());
        }
        if (req.modelId() != null) {
            agent.setModelId(req.modelId());
        }
        if (req.promptId() != null) {
            agent.setPromptId(req.promptId());
        }
        if (req.temperature() != null) {
            agent.setTemperature(req.temperature());
        }
        if (req.maxSteps() != null) {
            agent.setMaxSteps(req.maxSteps());
        }
        if (req.kbIds() != null) {
            agent.setKbIds(ConvertSupport.join(req.kbIds()));
            agent.setKbNames(ConvertSupport.join(req.kbIds().stream()
                    .map(KnowledgeBaseEnum::nameOf).toList()));
        }
        if (req.toolIds() != null) {
            agent.setToolIds(ConvertSupport.join(req.toolIds()));
        }
        if (req.status() != null) {
            agent.setStatus(req.status());
        }
        agent.setUpdatedAt(LocalDateTime.now().format(TS));
        agent.setUpdater(actor);
        agentManager.update(agent);
        return detail(id);
    }

    /**
     * 发布 Agent：状态置为已发布，版本号 +1。
     *
     * @param id       Agent ID
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 发布后的 Agent 详情
     */
    @Override
    public AgentRespVO publish(String id, String tenantId, String actor) {
        AgentDO agent = agentManager.findRequired(id);
        agent.setStatus(AgentStatusEnum.PUBLISHED.getLabel());
        // 版本号格式为 vN，去掉前缀 v 后自增
        String current = String.valueOf(agent.getVersion());
        int next = Integer.parseInt(current.substring(1)) + 1;
        agent.setVersion("v" + next);
        agent.setUpdatedAt(LocalDateTime.now().format(TS));
        agent.setUpdater(actor);
        agentManager.update(agent);
        return detail(id);
    }

    /**
     * 生成下一个 Agent ID：取现有 AG-xx 的最大序号 +1。
     *
     * @return 形如 AG-07 的新 ID
     */
    private String nextAgentId() {
        int max = 0;
        for (AgentDO agent : agentManager.listAll()) {
            String id = agent.getId();
            if (id != null && id.startsWith("AG-")) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(3)));
                } catch (NumberFormatException ignored) {
                    // 非标准 ID 不参与序号计算
                }
            }
        }
        return String.format("AG-%02d", max + 1);
    }

    /**
     * 构造列表视图。
     *
     * @param agent       Agent DO
     * @param promptNames Prompt ID → 名称映射
     * @return Agent 列表视图
     */
    private AgentRespVO toListView(AgentDO agent, Map<String, String> promptNames) {
        ModelRespVO model = catalogManager.getModel(agent.getModelId());
        int toolCount = ConvertSupport.split(agent.getToolIds()).size();
        String promptName = promptNames.getOrDefault(agent.getPromptId(), "-");
        return AgentConvert.toResp(agent, model, kbNamesOf(agent), toolCount, promptName);
    }

    /**
     * 获取知识库名称列表：优先读取库中已冗余的名称，缺失时按枚举回填。
     *
     * @param agent Agent DO
     * @return 知识库名称列表
     */
    private List<String> kbNamesOf(AgentDO agent) {
        List<String> names = ConvertSupport.split(agent.getKbNames());
        if (!names.isEmpty()) {
            return names;
        }
        return ConvertSupport.split(agent.getKbIds()).stream().map(KnowledgeBaseEnum::nameOf).toList();
    }

    /**
     * 构造 Agent 版本记录：上一稳定版本 + 当前线上版本。
     *
     * @param agent Agent DO
     * @return 版本记录列表
     */
    private List<AgentVersionVO> versionsOf(AgentDO agent) {
        String current = String.valueOf(agent.getVersion());
        String previous = "v" + (Integer.parseInt(current.substring(1)) - 1);
        return List.of(
                new AgentVersionVO(previous, "archived", "2026-10-30 10:20", agent.getOwner(),
                        "上一稳定版本"),
                new AgentVersionVO(current, "active", "2026-11-18 14:30", agent.getOwner(),
                        "当前线上版本"));
    }

    /**
     * 构造 Prompt ID → 名称映射。
     *
     * @return 名称映射
     */
    private Map<String, String> promptNames() {
        return promptService.options().stream()
                .collect(Collectors.toMap(p -> p.id(), p -> p.name(), (a, b) -> a));
    }
}
