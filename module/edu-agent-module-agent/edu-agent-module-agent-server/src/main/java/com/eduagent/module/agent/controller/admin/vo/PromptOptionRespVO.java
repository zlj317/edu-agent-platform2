package com.eduagent.module.agent.controller.admin.vo;

/**
 * Prompt 下拉选项 VO。
 *
 * @param id             Prompt ID
 * @param name           名称
 * @param currentVersion 当前主版本
 * @param scene          业务场景
 */
public record PromptOptionRespVO(String id, String name, String currentVersion, String scene) {
}
