package com.eduagent.module.chat.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 会话域内部链路契约。
 *
 * <p>治理服务通过 Feign 调用 chat 服务的 /internal/traces 获取真实链路，
 * 该路径不对外开放，也不出现在前端接口文档中。</p>
 */
@FeignClient(name = "edu-agent-chat", path = "/internal")
public interface TraceApi {

    /**
     * 查询最近链路。
     *
     * @param limit 返回链路数上限
     * @return 链路列表
     */
    @GetMapping("/traces")
    List<TraceDTO> recentTraces(@RequestParam("limit") int limit);
}
