package com.eduagent.module.govern.controller.admin.vo;

/**
 * 调整租户 Token 配额请求 VO。
 *
 * @param tenantId   租户 ID
 * @param dailyLimit 日配额（Token）
 */
public record CostQuotaUpdateReqVO(String tenantId, Long dailyLimit) {
}
