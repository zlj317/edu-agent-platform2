package com.eduagent.module.agent.controller.admin.vo;

/**
 * 发布 Prompt 版本请求 VO。
 *
 * @param version     要发布的版本号
 * @param grayPercent 灰度比例（0-100），>=100 视为全量
 * @param target      灰度分流策略
 */
public record PromptPublishReqVO(String version, Integer grayPercent, String target) {
}
