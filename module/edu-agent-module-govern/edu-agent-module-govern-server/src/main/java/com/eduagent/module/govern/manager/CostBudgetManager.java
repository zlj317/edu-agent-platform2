package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.govern.dal.dataobject.CostBudgetDO;
import com.eduagent.module.govern.dal.mapper.CostBudgetMapper;
import org.springframework.stereotype.Component;

/**
 * 成本预算管理器：按月份解析租户预算，缺失时回退平台预算与最新预算。
 */
@Component
public class CostBudgetManager {

    /** 预算 Mapper。 */
    private final CostBudgetMapper costBudgetMapper;

    /**
     * 构造函数。
     *
     * @param costBudgetMapper 预算 Mapper
     */
    public CostBudgetManager(CostBudgetMapper costBudgetMapper) {
        this.costBudgetMapper = costBudgetMapper;
    }

    /**
     * 解析月度预算：优先租户预算，其次平台预算，最后取该月最新一条。
     *
     * @param tenantId 租户 ID
     * @param month    月份
     * @return 预算；均不存在返回 null
     */
    public CostBudgetDO resolveMonthlyBudget(String tenantId, String month) {
        CostBudgetDO budget = null;
        if (tenantId != null && !tenantId.isBlank()) {
            budget = costBudgetMapper.selectOne(new LambdaQueryWrapper<CostBudgetDO>()
                    .eq(CostBudgetDO::getMonth, month).eq(CostBudgetDO::getTenantId, tenantId).last("LIMIT 1"));
        }
        if (budget == null) {
            budget = costBudgetMapper.selectOne(new LambdaQueryWrapper<CostBudgetDO>()
                    .eq(CostBudgetDO::getMonth, month).isNull(CostBudgetDO::getTenantId).last("LIMIT 1"));
        }
        if (budget == null) {
            budget = costBudgetMapper.selectOne(new LambdaQueryWrapper<CostBudgetDO>()
                    .eq(CostBudgetDO::getMonth, month).orderByDesc(CostBudgetDO::getCreateTime).last("LIMIT 1"));
        }
        return budget;
    }
}
