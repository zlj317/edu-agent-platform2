package com.eduagent.module.chat.manager;

import com.eduagent.module.knowledge.service.bo.KnowledgeRetrievalHitBO;

import java.util.List;

/**
 * 可替换的检索出口：单体版由 {@link RagManager} 直接调用知识模块实现；
 * 微服务化后可提供基于 Feign 的实现，只需替换该接口的 Bean 即可。
 */
public interface RemoteRetriever {

    /**
     * 执行知识检索。
     *
     * @param tenantId 租户 ID
     * @param query    查询语句
     * @param kbIds    限定知识库 ID，空表示全部
     * @param topK     返回条数
     * @return 命中的知识切片
     */
    List<KnowledgeRetrievalHitBO> retrieve(String tenantId, String query, List<String> kbIds, int topK);
}
