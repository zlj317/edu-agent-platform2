package com.eduagent.spi.core;

import com.eduagent.spi.model.MemoryItem;

import java.util.List;

/**
 * 三层记忆抽象：短期/情景/长期（FR-23）。
 *
 * <p>使用场景：会话过程中的记忆召回与写入，供上下文组装使用。
 * 短期工作记忆通常不落库，情景/长期记忆需结构化存储并按租户 + 用户隔离。</p>
 */
public interface MemoryStore {

    /**
     * 按查询召回记忆。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param query    检索语义或关键词
     * @param type     记忆类型（如 episodic/longTerm）；为空时的语义由实现决定
     * @param limit    返回条数上限
     * @return 记忆条目列表
     */
    List<MemoryItem> recall(String tenantId, String userId, String query, String type, int limit);

    /**
     * 写入一条记忆。
     *
     * @param item 记忆条目
     */
    void write(MemoryItem item);

    /**
     * 列出某用户全部记忆。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 记忆条目列表
     */
    List<MemoryItem> list(String tenantId, String userId);

    /**
     * 按 ID 查询记忆。
     *
     * @param id 记忆 ID
     * @return 记忆条目；不存在时返回 null
     */
    MemoryItem findById(String id);

    /**
     * 按 ID 删除记忆。
     *
     * @param id 记忆 ID
     */
    void delete(String id);
}
