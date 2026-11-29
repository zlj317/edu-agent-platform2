package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 成本预算数据对象，对应表 {@code cost_budget}。
 *
 * <p>预算按月维护，金额以微元存储（1 元 = 1,000,000 微元）；tenant_id 为空表示平台级
 * 默认预算。Cost 页面优先读取租户预算，缺失时回退到平台级预算。</p>
 */
@TableName("cost_budget")
public class CostBudgetDO extends BaseDO {

    /** 预算 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID，空表示平台级预算。 */
    private String tenantId;

    /** 预算月份（yyyy-MM）。 */
    private String month;

    /** 预算金额（微元）。 */
    private Long budgetMicros;

    /** 预警阈值百分比（达到即告警）。 */
    private Integer alertPercent;

    /** 获取预算 ID。 @return 预算 ID */
    public String getId() { return id; }

    /** 设置预算 ID。 @param id 预算 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取预算月份。 @return 预算月份 */
    public String getMonth() { return month; }

    /** 设置预算月份。 @param month 预算月份 */
    public void setMonth(String month) { this.month = month; }

    /** 获取预算金额（微元）。 @return 预算金额（微元） */
    public Long getBudgetMicros() { return budgetMicros; }

    /** 设置预算金额（微元）。 @param budgetMicros 预算金额（微元） */
    public void setBudgetMicros(Long budgetMicros) { this.budgetMicros = budgetMicros; }

    /** 获取预警阈值。 @return 预警阈值百分比 */
    public Integer getAlertPercent() { return alertPercent; }

    /** 设置预警阈值。 @param alertPercent 预警阈值百分比 */
    public void setAlertPercent(Integer alertPercent) { this.alertPercent = alertPercent; }
}
