package com.eduagent.module.govern.service;

import com.eduagent.common.PageResult;

import java.util.List;
import java.util.Map;

/**
 * 审计服务：真实查询 audit_log，并提供写审计能力。
 *
 * <p>审计只增不改；查询、统计、导出均按租户隔离。其他治理服务在完成关键写操作后
 * 调用 {@link #record} 留痕。</p>
 */
public interface AuditService {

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
    PageResult<Map<String, Object>> query(String tenantId, String keyword, String action,
                                          String result, int page, int size);

    /**
     * 查询单条审计详情。
     *
     * @param id 审计 ID
     * @return 审计详情
     */
    Map<String, Object> detail(String id);

    /**
     * 查询动作字典。
     *
     * @return 动作编码列表
     */
    List<String> actions();

    /**
     * 审计统计。
     *
     * @param tenantId 租户 ID
     * @return 统计指标
     */
    Map<String, Object> stats(String tenantId);

    /**
     * 导出审计 CSV。
     *
     * @param tenantId 租户 ID
     * @return CSV 文本
     */
    String exportCsv(String tenantId);

    /**
     * 写入一条审计记录。
     *
     * @param tenantId   租户 ID
     * @param actor      操作人
     * @param actorRole  角色
     * @param action     动作编码
     * @param resource   资源类型
     * @param resourceId 资源 ID
     * @param detail     详情
     * @param ip         来源 IP
     * @param result     结果
     */
    void record(String tenantId, String actor, String actorRole, String action, String resource,
                String resourceId, String detail, String ip, String result);

    /**
     * 查询最近审计记录。
     *
     * @param tenantId 租户 ID，可为空
     * @param limit    返回条数
     * @return 审计列表
     */
    List<Map<String, Object>> recent(String tenantId, int limit);
}
