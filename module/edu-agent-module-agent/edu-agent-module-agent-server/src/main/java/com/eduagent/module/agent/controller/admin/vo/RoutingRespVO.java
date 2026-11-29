package com.eduagent.module.agent.controller.admin.vo;

/**
 * 模型路由视图 VO，由 {@code platform_model} 实时计算得出。
 *
 * @param model      模型 ID
 * @param name       模型名称
 * @param weight     流量权重
 * @param latencyP95 P95 延迟（毫秒）
 * @param errorRate  错误率（小数形式，0.12 表示 12%）
 * @param enabled    是否启用
 * @param failover   是否具备故障转移资格（启用且健康）
 */
public record RoutingRespVO(String model, String name, Integer weight, Long latencyP95,
                            Double errorRate, Boolean enabled, Boolean failover) {
}
