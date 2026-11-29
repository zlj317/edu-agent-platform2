package com.eduagent.module.govern.manager;

import com.eduagent.module.system.dal.dataobject.TenantDO;
import com.eduagent.module.system.dal.mapper.TenantMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 租户管理器：封装 system_tenant 的列表、详情与配额更新。
 */
@Component
public class TenantManager {

    /** 租户 Mapper。 */
    private final TenantMapper tenantMapper;

    /**
     * 构造函数。
     *
     * @param tenantMapper 租户 Mapper
     */
    public TenantManager(TenantMapper tenantMapper) {
        this.tenantMapper = tenantMapper;
    }

    /**
     * 查询全部租户。
     *
     * @return 租户列表
     */
    public List<TenantDO> listAll() {
        return tenantMapper.selectList(null);
    }

    /**
     * 查询租户详情。
     *
     * @param id 租户 ID
     * @return 租户；不存在返回 null
     */
    public TenantDO findById(String id) {
        return tenantMapper.selectById(id);
    }

    /**
     * 更新租户。
     *
     * @param tenant 租户
     */
    public void update(TenantDO tenant) {
        tenantMapper.updateById(tenant);
    }
}
