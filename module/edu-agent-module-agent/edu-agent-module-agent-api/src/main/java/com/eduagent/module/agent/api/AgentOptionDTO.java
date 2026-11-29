package com.eduagent.module.agent.api;

/**
 * Agent 下拉选项。
 *
 * @param id     Agent ID
 * @param name   Agent 名称
 * @param status Agent 状态
 */
public record AgentOptionDTO(String id, String name, String status) {
}
