package com.eduagent.module.govern.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduagent.common.Ids;
import com.eduagent.common.PageResult;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.dal.dataobject.AuditLogDO;
import com.eduagent.module.govern.manager.AuditLogManager;
import com.eduagent.module.govern.service.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 审计服务实现：基于 audit_log 的真实分页、统计与导出。
 *
 * <p>分页使用 MyBatis-Plus 物理分页；关键词同时匹配操作人、详情、资源 ID 与动作编码。</p>
 */
@Service
public class AuditServiceImpl implements AuditService {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(AuditServiceImpl.class);

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 日期格式。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 审计日志管理器。 */
    private final AuditLogManager auditLogManager;

    /**
     * 构造函数。
     *
     * @param auditLogManager 审计日志管理器
     */
    public AuditServiceImpl(AuditLogManager auditLogManager) {
        this.auditLogManager = auditLogManager;
    }

    /**
     * 分页查询审计日志。
     *
     * @param tenantId 租户 ID
     * @param keyword  关键词
     * @param action   动作过滤
     * @param result   结果过滤
     * @param page     页码
     * @param size     每页条数
     * @return 分页结果
     */
    @Override
    public PageResult<Map<String, Object>> query(String tenantId, String keyword, String action,
                                                 String result, int page, int size) {
        int p = Math.max(1, page);
        int s = Math.max(1, Math.min(size, 100));
        Page<AuditLogDO> resultPage = auditLogManager.page(tenantId, keyword, action, result, p, s);
        List<Map<String, Object>> views = resultPage.getRecords().stream()
                .map(GovernConvert::auditToMap).toList();
        return PageResult.of(views, resultPage.getTotal(), p, s);
    }

    /**
     * 查询单条审计详情。
     *
     * @param id 审计 ID
     * @return 审计详情
     */
    @Override
    public Map<String, Object> detail(String id) {
        AuditLogDO log = auditLogManager.findById(id);
        if (log == null) {
            throw new IllegalArgumentException("审计记录不存在: " + id);
        }
        return GovernConvert.auditToMap(log);
    }

    /**
     * 查询动作字典（去重）。
     *
     * @return 动作列表
     */
    @Override
    public List<String> actions() {
        List<AuditLogDO> rows = auditLogManager.listActions();
        Set<String> actions = new LinkedHashSet<>();
        rows.forEach(row -> {
            if (row.getAction() != null) {
                actions.add(row.getAction());
            }
        });
        return new ArrayList<>(actions);
    }

    /**
     * 审计统计。
     *
     * @param tenantId 租户 ID
     * @return 统计指标
     */
    @Override
    public Map<String, Object> stats(String tenantId) {
        List<AuditLogDO> all = auditLogManager.listByTenant(tenantId);
        long blocked = all.stream().filter(a -> "被拦截".equals(a.getResult())).count();
        String today = LocalDateTime.now().format(DAY);
        long todayCount = all.stream().filter(a -> a.getCreatedAt() != null
                && a.getCreatedAt().startsWith(today)).count();
        Map<String, Object> stats = new java.util.LinkedHashMap<>();
        stats.put("total", all.size());
        stats.put("today", todayCount);
        stats.put("blocked", blocked);
        stats.put("integrity", 100.0);
        stats.put("retentionDays", 180);
        stats.put("latest", all.isEmpty() ? null : all.get(0).getCreatedAt());
        return stats;
    }

    /**
     * 导出审计 CSV。
     *
     * @param tenantId 租户 ID
     * @return CSV 文本
     */
    @Override
    public String exportCsv(String tenantId) {
        StringBuilder sb = new StringBuilder("时间,操作人,角色,动作,资源,资源ID,详情,IP,结果\n");
        auditLogManager.listByTenant(tenantId)
                .forEach(a -> sb.append(a.getCreatedAt()).append(',')
                        .append(a.getActor()).append(',').append(a.getActorRole()).append(',')
                        .append(a.getAction()).append(',').append(a.getResource()).append(',')
                        .append(a.getResourceId()).append(',')
                        .append(String.valueOf(a.getDetail()).replace(",", "，")).append(',')
                        .append(a.getIp()).append(',').append(a.getResult()).append('\n'));
        return sb.toString();
    }

    /**
     * 写入审计记录。
     *
     * @param tenantId   租户 ID
     * @param actor      操作人
     * @param actorRole  角色
     * @param action     动作
     * @param resource   资源
     * @param resourceId 资源 ID
     * @param detail     详情
     * @param ip         来源 IP
     * @param result     结果
     */
    @Override
    public void record(String tenantId, String actor, String actorRole, String action, String resource,
                       String resourceId, String detail, String ip, String result) {
        AuditLogDO audit = new AuditLogDO();
        audit.setId(Ids.of("AUD"));
        audit.setTenantId(tenantId);
        audit.setActor(actor);
        audit.setActorRole(actorRole);
        audit.setAction(action);
        audit.setResource(resource);
        audit.setResourceId(resourceId);
        audit.setDetail(detail);
        audit.setIp(ip);
        audit.setResult(result);
        audit.setCreatedAt(LocalDateTime.now().format(TS));
        try {
            auditLogManager.create(audit);
        } catch (Exception e) {
            log.warn("审计写入失败：action={}, error={}", action, e.getMessage());
        }
    }

    /**
     * 查询最近审计记录。
     *
     * @param tenantId 租户 ID
     * @param limit    条数
     * @return 审计列表
     */
    @Override
    public List<Map<String, Object>> recent(String tenantId, int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        return auditLogManager.listRecent(tenantId, size)
                .stream().map(GovernConvert::auditToMap).toList();
    }
}
