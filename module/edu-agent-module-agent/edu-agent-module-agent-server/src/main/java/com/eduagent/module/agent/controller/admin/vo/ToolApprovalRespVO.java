package com.eduagent.module.agent.controller.admin.vo;

import java.util.Map;

/**
 * 待人工确认的写操作审批单 VO。
 *
 * @param id        审批号
 * @param toolName  待执行工具名
 * @param args      调用参数快照
 * @param actor     发起人
 * @param role      发起人角色
 * @param createdAt 申请时间
 */
public record ToolApprovalRespVO(String id, String toolName, Map<String, Object> args,
                                 String actor, String role, String createdAt) {
}
