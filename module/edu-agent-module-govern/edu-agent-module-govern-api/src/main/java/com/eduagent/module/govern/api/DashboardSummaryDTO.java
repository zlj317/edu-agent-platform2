package com.eduagent.module.govern.api;

/**
 * 治理摘要 DTO。
 *
 * @param services   服务节点数
 * @param healthy    健康节点数
 * @param qps        当前 QPS
 * @param errorRate  错误率（百分比）
 * @param updatedAt  更新时间
 */
public record DashboardSummaryDTO(int services, int healthy, double qps, double errorRate, String updatedAt) {
}
