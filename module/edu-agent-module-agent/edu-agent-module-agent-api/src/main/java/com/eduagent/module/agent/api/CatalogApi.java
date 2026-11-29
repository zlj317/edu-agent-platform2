package com.eduagent.module.agent.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Agent 目录内部服务契约。
 *
 * <p>供会话、治理等微服务按需获取可用 Agent 选项，替代共享数据库表访问。</p>
 */
@FeignClient(name = "edu-agent-agent", path = "/internal")
public interface CatalogApi {

    /**
     * 查询全部 Agent 选项。
     *
     * @return Agent 选项列表
     */
    @GetMapping("/agents/options")
    List<AgentOptionDTO> listAgentOptions();
}
