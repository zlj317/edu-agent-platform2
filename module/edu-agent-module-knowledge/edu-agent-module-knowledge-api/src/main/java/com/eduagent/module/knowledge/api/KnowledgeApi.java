package com.eduagent.module.knowledge.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * 知识库内部服务契约。
 *
 * <p>供会话编排获取知识库简要列表，作为 RAG 检索前的路由依据。</p>
 */
@FeignClient(name = "edu-agent-knowledge", path = "/internal")
public interface KnowledgeApi {

    /**
     * 查询知识库简要列表。
     *
     * @return 知识库列表
     */
    @GetMapping("/bases")
    List<KnowledgeBaseBriefDTO> listBases();
}
