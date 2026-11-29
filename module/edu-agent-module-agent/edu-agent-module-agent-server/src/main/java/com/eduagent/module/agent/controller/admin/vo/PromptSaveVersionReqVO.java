package com.eduagent.module.agent.controller.admin.vo;

/**
 * 保存 Prompt 草稿版本请求 VO。
 *
 * @param content 新版本正文，为 null 时沿用最新版本正文
 * @param note    变更说明，为 null 时使用默认说明
 */
public record PromptSaveVersionReqVO(String content, String note) {
}
