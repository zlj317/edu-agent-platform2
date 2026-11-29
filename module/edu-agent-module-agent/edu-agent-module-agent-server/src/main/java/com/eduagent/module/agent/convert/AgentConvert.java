package com.eduagent.module.agent.convert;

import com.eduagent.module.agent.controller.admin.vo.AgentRespVO;
import com.eduagent.module.agent.controller.admin.vo.AgentVersionVO;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.ToolRespVO;
import com.eduagent.module.agent.dal.dataobject.AgentDO;

import java.util.List;

/**
 * Agent 对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class AgentConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private AgentConvert() {
    }

    /**
     * 转换为 Agent 列表项。
     *
     * @param agent      Agent DO
     * @param model      绑定模型，可为 null
     * @param kbNames    知识库名称列表
     * @param toolCount  工具数量
     * @param promptName Prompt 名称
     * @return Agent 列表视图
     */
    public static AgentRespVO toResp(AgentDO agent, ModelRespVO model, List<String> kbNames,
                                     Integer toolCount, String promptName) {
        return new AgentRespVO(agent.getId(), agent.getName(), agent.getCode(), agent.getScene(),
                agent.getDescription(), agent.getModelId(), agent.getPromptId(),
                ConvertSupport.split(agent.getKbIds()), ConvertSupport.split(agent.getToolIds()),
                agent.getStatus(), agent.getVersion(), agent.getOwner(), agent.getTemperature(),
                agent.getMaxSteps(), agent.getTodaySessions(), agent.getSatisfaction(),
                agent.getCitationCoverage(), agent.getAvgLatencyMs(), ConvertSupport.split(agent.getTags()),
                agent.getUpdatedAt(),
                // 模型展示字段：模型缺失时保持 null，由 NON_NULL 省略
                model == null ? null : model.name(),
                model == null ? null : model.vendor(),
                model == null ? null : model.deployment(),
                kbNames, toolCount, promptName, null, null, null, null, null);
    }

    /**
     * 在列表项基础上补齐详情字段。
     *
     * @param base     列表视图
     * @param modelInfo 模型完整信息
     * @param prompt    Prompt 详情
     * @param tools     工具清单
     * @param guardrails 护栏策略
     * @param versions  版本记录
     * @return Agent 详情视图
     */
    public static AgentRespVO withDetail(AgentRespVO base, ModelRespVO modelInfo, PromptRespVO prompt,
                                         List<ToolRespVO> tools, List<String> guardrails,
                                         List<AgentVersionVO> versions) {
        return new AgentRespVO(base.id(), base.name(), base.code(), base.scene(), base.description(),
                base.modelId(), base.promptId(), base.kbIds(), base.toolIds(), base.status(),
                base.version(), base.owner(), base.temperature(), base.maxSteps(), base.todaySessions(),
                base.satisfaction(), base.citationCoverage(), base.avgLatencyMs(), base.tags(),
                base.updatedAt(), base.modelName(), base.vendor(), base.deployment(), base.kbNames(),
                base.toolCount(), base.promptName(), modelInfo, prompt, tools, guardrails, versions);
    }
}
