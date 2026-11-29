package com.eduagent.module.govern.service;

import com.eduagent.common.PageResult;

import java.util.Map;

/**
 * 成本服务：按 usage_record 真实聚合并读取 cost_budget 预算。
 */
public interface CostService {

    /**
     * 查询用量与成本汇总。
     *
     * @param tenantId 租户 ID，空表示全量
     * @param days     统计窗口天数
     * @return 汇总视图
     */
    Map<String, Object> summary(String tenantId, int days);

    /**
     * 分页查询用量明细。
     *
     * @param page     页码
     * @param size     每页条数
     * @param tenantId 租户 ID
     * @param model    模型过滤
     * @return 分页结果
     */
    PageResult<Map<String, Object>> records(int page, int size, String tenantId, String model);

    /**
     * 导出用量 CSV。
     *
     * @param tenantId 租户 ID
     * @return CSV 文本
     */
    String exportCsv(String tenantId);

    /**
     * 更新租户日配额。
     *
     * @param tenantId   租户 ID
     * @param dailyLimit 日配额
     * @param actor      操作人
     * @return 更新结果
     */
    Map<String, Object> updateQuota(String tenantId, long dailyLimit, String actor);
}
