package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 供应商视图 VO，字段与旧版供应商目录 JSON 完全一致。
 *
 * @param id        供应商 ID
 * @param name      供应商名称
 * @param type      接入类型
 * @param endpoint  服务端点
 * @param region    区域
 * @param status    健康状态
 * @param latencyP95 P95 延迟（毫秒）
 * @param errorRate 错误率（百分比）
 * @param qps       QPS
 * @param models    承载模型 ID 列表
 * @param weight    流量权重
 */
public record ProviderRespVO(String id, String name, String type, String endpoint, String region,
                             String status, Long latencyP95, Double errorRate, Integer qps,
                             List<String> models, Integer weight) {
}
