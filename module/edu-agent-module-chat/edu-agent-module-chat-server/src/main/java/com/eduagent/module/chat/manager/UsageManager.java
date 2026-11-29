package com.eduagent.module.chat.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.chat.dal.mapper.UsageRecordMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 用量管理器：封装 usage_record 的流水写入与按租户查询。
 *
 * <p>金额以微元落库，聚合与展示折算由服务层负责；租户为空表示全量查询。</p>
 */
@Component
public class UsageManager {

    /** 用量 Mapper。 */
    private final UsageRecordMapper usageRecordMapper;

    /**
     * 构造函数，注入用量 Mapper。
     *
     * @param usageRecordMapper 用量 Mapper
     */
    public UsageManager(UsageRecordMapper usageRecordMapper) {
        this.usageRecordMapper = usageRecordMapper;
    }

    /**
     * 写入一条用量流水。
     *
     * @param record 用量记录
     */
    public void save(UsageRecordDO record) {
        usageRecordMapper.insert(record);
    }

    /**
     * 查询全部或指定租户的用量记录。
     *
     * @param tenantId 租户 ID，空表示全量
     * @return 用量记录
     */
    public List<UsageRecordDO> listByTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return usageRecordMapper.selectList(null);
        }
        return usageRecordMapper.selectList(new LambdaQueryWrapper<UsageRecordDO>()
                .eq(UsageRecordDO::getTenantId, tenantId));
    }
}
