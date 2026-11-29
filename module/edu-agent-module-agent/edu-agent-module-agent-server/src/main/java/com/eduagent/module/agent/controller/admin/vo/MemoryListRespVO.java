package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 记忆列表视图 VO，字段与旧版记忆列表 JSON 完全一致。
 *
 * @param items       记忆条目
 * @param total       总数
 * @param longTerm    长期记忆数量
 * @param episode     情景记忆数量
 * @param conflicts   冲突数量
 * @param writePolicy 写入策略
 */
public record MemoryListRespVO(List<MemoryItemRespVO> items, Integer total, Long longTerm, Long episode,
                               Long conflicts, MemoryWritePolicyVO writePolicy) {
}
