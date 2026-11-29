package com.eduagent.module.agent.controller.admin.vo;

/**
 * 审批工具调用请求 VO。
 *
 * @param approved 是否通过，为 null 时默认 true
 */
public record ToolApproveReqVO(Boolean approved) {
}
