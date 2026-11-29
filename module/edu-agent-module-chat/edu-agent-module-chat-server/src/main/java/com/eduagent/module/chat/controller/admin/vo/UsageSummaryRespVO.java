package com.eduagent.module.chat.controller.admin.vo;

import java.util.List;

/**
 * 用量与成本汇总响应 VO，由 usage_record 真实记录聚合得到。
 *
 * @param totalCostMicros  总成本（微元）
 * @param totalCost        总成本（元，保留两位）
 * @param totalTokens      总 Token
 * @param totalCalls       总调用次数
 * @param promptTokens     输入 Token 合计
 * @param completionTokens 输出 Token 合计
 * @param byModel          按模型聚合
 * @param byTenant         按租户聚合
 * @param trend            按日趋势
 */
public record UsageSummaryRespVO(Long totalCostMicros, Double totalCost, Long totalTokens, Long totalCalls,
                                 Long promptTokens, Long completionTokens,
                                 List<ModelUsage> byModel, List<TenantUsage> byTenant,
                                 List<DailyUsage> trend) {

    /**
     * 模型维度用量。
     *
     * @param model       模型 ID
     * @param tokens      总 Token
     * @param costMicros  成本（微元）
     * @param calls       调用次数
     * @param share       成本占比（百分比）
     */
    public record ModelUsage(String model, Long tokens, Long costMicros, Long calls, Double share) {
    }

    /**
     * 租户维度用量。
     *
     * @param tenantId   租户 ID
     * @param tokens     总 Token
     * @param costMicros 成本（微元）
     * @param calls      调用次数
     */
    public record TenantUsage(String tenantId, Long tokens, Long costMicros, Long calls) {
    }

    /**
     * 日维度用量。
     *
     * @param date  日期（MM-dd）
     * @param cost  成本（元，保留两位）
     * @param tokens 总 Token
     */
    public record DailyUsage(String date, Double cost, Long tokens) {
    }
}
