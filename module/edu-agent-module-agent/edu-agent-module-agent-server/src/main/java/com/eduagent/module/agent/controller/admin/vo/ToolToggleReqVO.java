package com.eduagent.module.agent.controller.admin.vo;

/**
 * 启用/停用工具请求 VO。
 *
 * @param enabled 是否启用，为 null 时默认 true
 */
public record ToolToggleReqVO(Boolean enabled) {
}
