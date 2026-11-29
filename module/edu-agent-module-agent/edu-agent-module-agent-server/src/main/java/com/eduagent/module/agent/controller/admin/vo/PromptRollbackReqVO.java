package com.eduagent.module.agent.controller.admin.vo;

/**
 * 回滚 Prompt 版本请求 VO。
 *
 * @param version 回滚目标版本号
 */
public record PromptRollbackReqVO(String version) {
}
