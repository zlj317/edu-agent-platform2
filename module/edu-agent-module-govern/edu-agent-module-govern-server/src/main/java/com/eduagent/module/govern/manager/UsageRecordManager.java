package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.chat.dal.mapper.UsageRecordMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 用量记录管理器：封装 usage_record 的窗口查询、明细分页与模型字典。
 */
@Component
public class UsageRecordManager {

    /** 用量 Mapper。 */
    private final UsageRecordMapper usageRecordMapper;

    /**
     * 构造函数。
     *
     * @param usageRecordMapper 用量 Mapper
     */
    public UsageRecordManager(UsageRecordMapper usageRecordMapper) {
        this.usageRecordMapper = usageRecordMapper;
    }

    /**
     * 查询指定日期之后的用量记录。
     *
     * @param tenantId 租户 ID，为空表示不限租户
     * @param fromDate 起始日期
     * @return 用量记录
     */
    public List<UsageRecordDO> listSince(String tenantId, String fromDate) {
        return usageRecordMapper.selectList(new LambdaQueryWrapper<UsageRecordDO>()
                .eq(tenantId != null && !tenantId.isBlank(), UsageRecordDO::getTenantId, tenantId)
                .ge(UsageRecordDO::getCreatedAt, fromDate));
    }

    /**
     * 查询租户全部用量记录（按创建时间倒序）。
     *
     * @param tenantId 租户 ID，为空表示不限租户
     * @return 用量记录
     */
    public List<UsageRecordDO> listByTenant(String tenantId) {
        return usageRecordMapper.selectList(new LambdaQueryWrapper<UsageRecordDO>()
                .eq(tenantId != null && !tenantId.isBlank(), UsageRecordDO::getTenantId, tenantId)
                .orderByDesc(UsageRecordDO::getCreatedAt));
    }

    /**
     * 查询已使用的模型编码（按创建时间倒序）。
     *
     * @return 含模型字段的用量记录
     */
    public List<UsageRecordDO> listUsedModels() {
        return usageRecordMapper.selectList(new LambdaQueryWrapper<UsageRecordDO>()
                .select(UsageRecordDO::getModel)
                .orderByDesc(UsageRecordDO::getCreatedAt));
    }

    /**
     * 分页查询用量明细（按创建时间倒序）。
     *
     * @param pageNo   页码
     * @param pageSize 每页条数
     * @param tenantId 租户 ID
     * @param model    模型
     * @return 分页结果
     */
    public Page<UsageRecordDO> pageByTenantAndModel(int pageNo, int pageSize, String tenantId, String model) {
        return usageRecordMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<UsageRecordDO>()
                        .eq(tenantId != null && !tenantId.isBlank(), UsageRecordDO::getTenantId, tenantId)
                        .eq(model != null && !model.isBlank(), UsageRecordDO::getModel, model)
                        .orderByDesc(UsageRecordDO::getCreatedAt));
    }
}
