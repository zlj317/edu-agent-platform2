package com.eduagent.module.system.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 系统域内部服务契约。
 *
 * <p>供其它微服务按用户 ID 获取用户简要信息，避免跨库直连系统库；
 * 实际实现由 system-server 的 /internal 接口提供。</p>
 */
@FeignClient(name = "edu-agent-system", path = "/internal")
public interface SystemApi {

    /**
     * 查询用户简要信息。
     *
     * @param id 用户 ID
     * @return 用户简要信息
     */
    @GetMapping("/users/{id}")
    UserBriefDTO getUser(@PathVariable("id") String id);
}
