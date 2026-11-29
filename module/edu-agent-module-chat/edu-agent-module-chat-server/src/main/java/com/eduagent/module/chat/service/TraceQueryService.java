package com.eduagent.module.chat.service;

import com.eduagent.module.chat.controller.admin.vo.TraceOverviewRespVO;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;

import java.util.List;

/**
 * 轨迹查询服务：为可观测页面提供真实 trace_step 查询。
 *
 * <p>单体版由 govern 模块直接注入；微服务化后可用 Feign 实现同一接口。</p>
 */
public interface TraceQueryService {

    /**
     * 查询最近链路概览（按 traceId 聚合）。
     *
     * @param limit 返回链路数上限
     * @return 链路概览列表
     */
    List<TraceOverviewRespVO> recentTraces(int limit);

    /**
     * 查询指定链路的步骤明细。
     *
     * @param traceId 链路 ID
     * @return 步骤列表（按步骤号升序）
     */
    List<TraceStepRespVO> traceDetail(String traceId);
}
