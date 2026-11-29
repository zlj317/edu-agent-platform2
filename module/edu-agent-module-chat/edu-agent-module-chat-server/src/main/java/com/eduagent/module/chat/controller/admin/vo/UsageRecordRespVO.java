package com.eduagent.module.chat.controller.admin.vo;

/**
 * 用量明细响应 VO，字段与旧版 Cost 明细 JSON 一致。
 *
 * @param id               记录 ID
 * @param tenantId         租户 ID
 * @param appId            应用 ID
 * @param model            模型 ID
 * @param promptTokens     输入 Token
 * @param completionTokens 输出 Token
 * @param tokens           总 Token
 * @param costMicros       成本（微元）
 * @param cost             成本（元，保留两位）
 * @param createdAt        创建时间
 */
public record UsageRecordRespVO(String id, String tenantId, String appId, String model,
                                Long promptTokens, Long completionTokens, Long tokens,
                                Long costMicros, Double cost, String createdAt) {
}
