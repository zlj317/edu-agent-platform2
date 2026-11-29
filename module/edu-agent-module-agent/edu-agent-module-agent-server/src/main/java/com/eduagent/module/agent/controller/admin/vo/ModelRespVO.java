package com.eduagent.module.agent.controller.admin.vo;

/**
 * 模型视图 VO，字段与旧版模型目录 JSON 完全一致。
 *
 * @param id            模型 ID
 * @param name          模型名称
 * @param vendor        厂商
 * @param type          类型：chat / embedding / rerank
 * @param deployment    部署方式
 * @param contextWindow 上下文窗口
 * @param inputPrice    输入单价（元/千 Token）
 * @param outputPrice   输出单价（元/千 Token）
 * @param enabled       是否启用
 * @param weight        流量权重
 * @param latencyP95    P95 延迟（毫秒）
 * @param qps           QPS
 * @param errorRate     错误率（百分比）
 * @param todayCalls    今日调用量
 * @param todayTokens   今日 Token 数
 * @param status        健康状态
 * @param providerId    供应商 ID
 * @param note          备注
 */
public record ModelRespVO(String id, String name, String vendor, String type, String deployment,
                          Integer contextWindow, Double inputPrice, Double outputPrice, Boolean enabled,
                          Integer weight, Long latencyP95, Integer qps, Double errorRate,
                          Integer todayCalls, Long todayTokens, String status, String providerId,
                          String note) {
}
