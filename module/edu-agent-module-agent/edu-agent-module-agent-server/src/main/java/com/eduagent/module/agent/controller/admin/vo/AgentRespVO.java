package com.eduagent.module.agent.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Agent 视图 VO，同时服务于列表与详情接口。
 *
 * <p>列表只输出基础字段与 modelName / kbNames / toolCount / promptName；
 * 详情额外填充 modelInfo / prompt / tools / guardrails / versions。
 * 使用 NON_NULL 保证列表不会输出详情字段，与旧版 JSON 结构一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AgentRespVO(
        /** Agent ID。 */
        String id,
        /** Agent 名称。 */
        String name,
        /** Agent 编码。 */
        String code,
        /** 业务场景。 */
        String scene,
        /** 场景说明。 */
        String description,
        /** 绑定模型 ID。 */
        String modelId,
        /** 绑定 Prompt ID。 */
        String promptId,
        /** 知识库 ID 列表。 */
        List<String> kbIds,
        /** 工具名列表。 */
        List<String> toolIds,
        /** 状态。 */
        String status,
        /** 当前版本号。 */
        String version,
        /** 负责人。 */
        String owner,
        /** 采样温度。 */
        Double temperature,
        /** 最大步骤数。 */
        Integer maxSteps,
        /** 今日会话量。 */
        Integer todaySessions,
        /** 满意度。 */
        Double satisfaction,
        /** 引用覆盖率。 */
        Double citationCoverage,
        /** 平均延迟（毫秒）。 */
        Integer avgLatencyMs,
        /** 标签列表。 */
        List<String> tags,
        /** 更新时间展示串。 */
        String updatedAt,
        /** 模型展示名称。 */
        String modelName,
        /** 模型厂商。 */
        String vendor,
        /** 模型部署方式。 */
        String deployment,
        /** 知识库名称列表。 */
        List<String> kbNames,
        /** 绑定工具数量。 */
        Integer toolCount,
        /** Prompt 名称。 */
        String promptName,
        /** 模型完整信息（详情）。 */
        ModelRespVO modelInfo,
        /** Prompt 详情（详情）。 */
        PromptRespVO prompt,
        /** 工具清单（详情）。 */
        List<ToolRespVO> tools,
        /** 护栏策略（详情）。 */
        List<String> guardrails,
        /** 版本记录（详情）。 */
        List<AgentVersionVO> versions) {
}
