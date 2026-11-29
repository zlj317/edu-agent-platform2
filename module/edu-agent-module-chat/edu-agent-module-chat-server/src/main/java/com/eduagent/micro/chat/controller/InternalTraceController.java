package com.eduagent.micro.chat.controller;

import com.eduagent.module.chat.api.TraceDTO;
import com.eduagent.module.chat.controller.admin.vo.TraceOverviewRespVO;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.chat.service.TraceQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 会话域内部链路接口。
 *
 * <p>仅供治理服务通过 Feign 调用，路径 /internal/traces 不在前端公开文档中；
 * 返回结构使用 chat-api 中的 {@link TraceDTO}，与治理侧契约保持一致。</p>
 *
 * <p>该接口不经过 /api 前缀，框架的鉴权过滤器会直接放行，属于集群内部调用。</p>
 */
@RestController
@RequestMapping("/internal")
public class InternalTraceController {

    /** 链路查询服务。 */
    private final TraceQueryService traceQueryService;

    /**
     * 构造函数。
     *
     * @param traceQueryService 链路查询服务
     */
    public InternalTraceController(TraceQueryService traceQueryService) {
        this.traceQueryService = traceQueryService;
    }

    /**
     * 查询最近链路及其步骤明细。
     *
     * @param limit 链路数上限，默认 20，内部夹在 1~100
     * @return 链路 DTO 列表
     */
    @GetMapping("/traces")
    public List<TraceDTO> recentTraces(@RequestParam(value = "limit", defaultValue = "20") int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        List<TraceDTO> result = new ArrayList<>();
        for (TraceOverviewRespVO overview : traceQueryService.recentTraces(size)) {
            // 概览只含步骤数，这里补查步骤明细，转换成内部契约需要的精简步骤
            List<TraceDTO.TraceStepDTO> steps = new ArrayList<>();
            for (TraceStepRespVO step : traceQueryService.traceDetail(overview.traceId())) {
                steps.add(new TraceDTO.TraceStepDTO(step.name(), step.durationMs(), step.status()));
            }
            result.add(new TraceDTO(overview.traceId(), overview.conversationId(), overview.startedAt(),
                    overview.entry(), overview.durationMs(), overview.status(), overview.types(), steps));
        }
        return result;
    }
}
