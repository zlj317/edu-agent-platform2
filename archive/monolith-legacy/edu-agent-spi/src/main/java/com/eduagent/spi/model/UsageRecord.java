package com.eduagent.spi.model;

/**
 * 用量流水（对应表 usage_record，按月分区）。
 *
 * @param id               记录 ID
 * @param tenantId         租户 ID
 * @param appId            应用 ID
 * @param model            模型标识；纯工具调用时可为空
 * @param toolId           工具 ID；纯模型调用时可为空
 * @param promptTokens     输入 Token 数
 * @param completionTokens 输出 Token 数
 * @param costMicros       费用，单位为微元（1 元 = 1,000,000 微元）
 * @param createdAt        创建时间（字符串时间戳）
 */
public record UsageRecord(
        String id,
        String tenantId,
        String appId,
        String model,
        String toolId,
        long promptTokens,
        long completionTokens,
        long costMicros,
        String createdAt
) {
}
