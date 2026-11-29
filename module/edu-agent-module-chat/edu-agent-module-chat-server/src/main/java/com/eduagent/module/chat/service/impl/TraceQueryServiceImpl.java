package com.eduagent.module.chat.service.impl;

import com.eduagent.module.chat.controller.admin.vo.TraceOverviewRespVO;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.chat.convert.TraceConvert;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.manager.TraceManager;
import com.eduagent.module.chat.service.TraceQueryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 轨迹查询服务实现：真实查询 trace_step，并按 traceId 聚合成链路概览。
 *
 * <p>聚合规则与旧版一致：链路耗时为各步骤耗时之和；任一步骤 failed / blocked 即整条链路为 ERROR。</p>
 */
@Service
public class TraceQueryServiceImpl implements TraceQueryService {

    /** 链路管理器。 */
    private final TraceManager traceManager;

    /**
     * 构造函数，注入链路管理器。
     *
     * @param traceManager 链路管理器
     */
    public TraceQueryServiceImpl(TraceManager traceManager) {
        this.traceManager = traceManager;
    }

    /**
     * 查询最近链路概览。
     *
     * @param limit 链路数上限
     * @return 链路概览
     */
    @Override
    public List<TraceOverviewRespVO> recentTraces(int limit) {
        // 取更多步骤后再聚合，避免 limit 按步骤数截断导致链路不完整
        List<TraceStepDO> recent = traceManager.recent(Math.max(1, Math.min(limit, 100)) * 10);
        Map<String, List<TraceStepDO>> grouped = new LinkedHashMap<>();
        for (TraceStepDO step : recent) {
            grouped.computeIfAbsent(step.getTraceId(), k -> new ArrayList<>()).add(step);
        }
        List<TraceOverviewRespVO> rows = new ArrayList<>();
        for (Map.Entry<String, List<TraceStepDO>> entry : grouped.entrySet()) {
            if (rows.size() >= Math.max(1, Math.min(limit, 100))) {
                break;
            }
            List<TraceStepDO> steps = entry.getValue();
            long total = steps.stream().mapToLong(s -> s.getDurationMs() == null ? 0L : s.getDurationMs()).sum();
            boolean failed = steps.stream().anyMatch(s -> "failed".equals(s.getStatus())
                    || "blocked".equals(s.getStatus()));
            rows.add(new TraceOverviewRespVO(entry.getKey(), steps.get(0).getConversationId(),
                    steps.get(0).getCreatedAt(), total, steps.size(), failed ? "ERROR" : "OK",
                    steps.get(0).getName(),
                    steps.stream().map(TraceStepDO::getType).distinct().toList()));
        }
        return rows;
    }

    /**
     * 查询链路步骤明细。
     *
     * @param traceId 链路 ID
     * @return 步骤列表
     */
    @Override
    public List<TraceStepRespVO> traceDetail(String traceId) {
        return traceManager.listByTraceId(traceId).stream().map(TraceConvert::toResp).toList();
    }
}
