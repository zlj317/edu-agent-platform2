package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 更新 Agent 请求 VO。
 *
 * <p>仅包含旧版白名单字段，避免误改 ID、版本等关键属性。</p>
 *
 * @param name        Agent 名称
 * @param description 场景说明
 * @param modelId     绑定模型 ID
 * @param promptId    绑定 Prompt ID
 * @param temperature 采样温度
 * @param maxSteps    最大步骤数
 * @param kbIds       知识库 ID 列表
 * @param toolIds     工具名列表
 * @param status      状态
 */
public record AgentUpdateReqVO(String name, String description, String modelId, String promptId,
                               Double temperature, Integer maxSteps, List<String> kbIds,
                               List<String> toolIds, String status) {
}
