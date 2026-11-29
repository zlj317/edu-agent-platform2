package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduagent.module.govern.dal.dataobject.AuditLogDO;
import com.eduagent.module.govern.dal.mapper.AuditLogMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 审计日志管理器：封装 audit_log 的分页、字典、最近记录与写入。
 *
 * <p>查询条件统一在此构造：关键词同时匹配操作人、详情、资源 ID 与动作编码，
 * 列表统一按创建时间倒序。</p>
 */
@Component
public class AuditLogManager {

    /** 审计 Mapper。 */
    private final AuditLogMapper auditLogMapper;

    /**
     * 构造函数。
     *
     * @param auditLogMapper 审计 Mapper
     */
    public AuditLogManager(AuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    /**
     * 分页查询审计日志。
     *
     * @param tenantId 租户 ID
     * @param keyword  关键词
     * @param action   动作过滤
     * @param result   结果过滤
     * @param pageNo   页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    public Page<AuditLogDO> page(String tenantId, String keyword, String action, String result,
                                 int pageNo, int pageSize) {
        return auditLogMapper.selectPage(new Page<>(pageNo, pageSize),
                wrapper(tenantId, keyword, action, result));
    }

    /**
     * 构造查询条件。
     *
     * @param tenantId 租户 ID
     * @param keyword  关键词
     * @param action   动作
     * @param result   结果
     * @return 查询条件
     */
    private LambdaQueryWrapper<AuditLogDO> wrapper(String tenantId, String keyword, String action, String result) {
        LambdaQueryWrapper<AuditLogDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(tenantId != null && !tenantId.isBlank(), AuditLogDO::getTenantId, tenantId)
                .eq(action != null && !action.isBlank(), AuditLogDO::getAction, action)
                .eq(result != null && !result.isBlank(), AuditLogDO::getResult, result);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(AuditLogDO::getActor, keyword)
                    .or().like(AuditLogDO::getDetail, keyword)
                    .or().like(AuditLogDO::getResourceId, keyword)
                    .or().like(AuditLogDO::getAction, keyword));
        }
        wrapper.orderByDesc(AuditLogDO::getCreatedAt).orderByDesc(AuditLogDO::getId);
        return wrapper;
    }

    /**
     * 查询单条审计记录。
     *
     * @param id 审计 ID
     * @return 审计记录；不存在返回 null
     */
    public AuditLogDO findById(String id) {
        return auditLogMapper.selectById(id);
    }

    /**
     * 查询动作字典（按创建时间倒序，由调用方去重）。
     *
     * @return 动作记录
     */
    public List<AuditLogDO> listActions() {
        return auditLogMapper.selectList(new LambdaQueryWrapper<AuditLogDO>()
                .select(AuditLogDO::getAction)
                .orderByDesc(AuditLogDO::getCreatedAt));
    }

    /**
     * 查询租户全部审计记录（按创建时间倒序）。
     *
     * @param tenantId 租户 ID
     * @return 审计记录
     */
    public List<AuditLogDO> listByTenant(String tenantId) {
        return auditLogMapper.selectList(new LambdaQueryWrapper<AuditLogDO>()
                .eq(tenantId != null && !tenantId.isBlank(), AuditLogDO::getTenantId, tenantId)
                .orderByDesc(AuditLogDO::getCreatedAt));
    }

    /**
     * 查询最近审计记录。
     *
     * @param tenantId 租户 ID
     * @param limit    条数
     * @return 审计记录
     */
    public List<AuditLogDO> listRecent(String tenantId, int limit) {
        return auditLogMapper.selectList(new LambdaQueryWrapper<AuditLogDO>()
                .eq(tenantId != null && !tenantId.isBlank(), AuditLogDO::getTenantId, tenantId)
                .orderByDesc(AuditLogDO::getCreatedAt)
                .orderByDesc(AuditLogDO::getId)
                .last("LIMIT " + limit));
    }

    /**
     * 写入审计记录。
     *
     * @param audit 审计记录
     */
    public void create(AuditLogDO audit) {
        auditLogMapper.insert(audit);
    }
}
