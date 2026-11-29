package com.eduagent.spi.port;

import com.eduagent.spi.model.UsageRecord;

import java.util.List;

/**
 * 计量流水端口：按租户/应用/模型/工具四维归因。
 *
 * <p>使用场景：记录每次模型/工具调用的 Token 与费用，
 * 供成本报表、配额校验与账单结算使用。</p>
 */
public interface UsagePort {

    /**
     * 写入一条用量流水。
     *
     * @param usage 用量记录
     */
    void record(UsageRecord usage);

    /**
     * 查询全部用量流水。
     *
     * @return 用量流水列表（按创建时间倒序）
     */
    List<UsageRecord> listAll();

    /**
     * 查询指定租户的用量流水。
     *
     * @param tenantId 租户 ID
     * @return 用量流水列表（按创建时间倒序）
     */
    List<UsageRecord> listByTenant(String tenantId);

    /**
     * 统计指定租户的累计费用。
     *
     * @param tenantId 租户 ID
     * @return 累计费用，单位为微元（1 元 = 1,000,000 微元）
     */
    long totalCostMicros(String tenantId);

    /**
     * 统计指定租户的累计 Token 数（输入 + 输出）。
     *
     * @param tenantId 租户 ID
     * @return 累计 Token 数
     */
    long totalTokens(String tenantId);
}
