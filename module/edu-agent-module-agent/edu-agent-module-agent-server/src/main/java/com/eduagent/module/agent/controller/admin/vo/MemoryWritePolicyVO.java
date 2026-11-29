package com.eduagent.module.agent.controller.admin.vo;

/**
 * 记忆写入策略 VO。
 *
 * @param confidenceThreshold 置信度阈值
 * @param dedupeSimilarity    去重相似度
 * @param ttlDays             TTL 天数
 * @param conflictQueue       是否启用冲突队列
 */
public record MemoryWritePolicyVO(double confidenceThreshold, double dedupeSimilarity,
                                  int ttlDays, boolean conflictQueue) {
}
