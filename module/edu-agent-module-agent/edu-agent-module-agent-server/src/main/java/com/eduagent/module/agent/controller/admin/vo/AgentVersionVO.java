package com.eduagent.module.agent.controller.admin.vo;

/**
 * Agent 版本记录 VO。
 *
 * @param version   版本号
 * @param status    状态
 * @param createdAt 创建时间
 * @param author    作者
 * @param note      变更说明
 */
public record AgentVersionVO(String version, String status, String createdAt, String author, String note) {
}
