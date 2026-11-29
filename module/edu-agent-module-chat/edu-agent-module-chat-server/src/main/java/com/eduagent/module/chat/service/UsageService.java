package com.eduagent.module.chat.service;

import com.eduagent.module.chat.controller.admin.vo.UsageRecordRespVO;
import com.eduagent.module.chat.controller.admin.vo.UsageSummaryRespVO;

import java.util.List;

/**
 * 用量服务：Token 与成本的写入、汇总与明细查询。
 *
 * <p>所有汇总均由 usage_record 真实记录聚合得到，不预置任何演示用量。</p>
 */
public interface UsageService {

    /**
     * 写入一条用量流水。
     *
     * @param tenantId         租户 ID
     * @param appId            应用 ID（Agent 编码）
     * @param model            模型 ID
     * @param promptTokens     输入 Token
     * @param completionTokens 输出 Token
     * @param costMicros       成本（微元）
     */
    void record(String tenantId, String appId, String model, long promptTokens,
                long completionTokens, long costMicros);

    /**
     * 查询用量汇总。
     *
     * @param tenantId 租户 ID，空表示全量
     * @param days     统计窗口天数（7~30）
     * @return 汇总视图
     */
    UsageSummaryRespVO summary(String tenantId, int days);

    /**
     * 查询用量明细。
     *
     * @param tenantId 租户 ID，空表示全量
     * @param model    模型 ID，空表示全量
     * @return 明细列表（按时间倒序）
     */
    List<UsageRecordRespVO> records(String tenantId, String model);
}
