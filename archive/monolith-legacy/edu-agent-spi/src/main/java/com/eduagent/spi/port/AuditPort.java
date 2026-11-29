package com.eduagent.spi.port;

import com.eduagent.spi.model.AuditRecord;

import java.util.List;

/**
 * 审计端口：关键操作 100% 留痕，支持按租户导出审计包。
 *
 * <p>使用场景：登录、配置变更、工具调用、数据导出等关键操作统一写入审计日志，
 * 并提供按条件分页查询与按租户导出能力。</p>
 *
 * <p>约束：审计写入不应阻断主业务流程，通常异步或失败降级处理。</p>
 */
public interface AuditPort {

    /**
     * 写入一条审计记录。
     *
     * @param audit 审计记录
     */
    void record(AuditRecord audit);

    /**
     * 按条件分页查询审计记录。
     *
     * @param tenantId 租户 ID（为空表示不限制）
     * @param keyword  模糊关键词，匹配操作人/动作/资源/详情（为空表示不限制）
     * @param action   动作精确匹配（为空表示不限制）
     * @param result   结果精确匹配（为空表示不限制）
     * @param page     页码，从 1 开始
     * @param size     每页条数
     * @return 当前页审计记录（按创建时间倒序）
     */
    List<AuditRecord> query(String tenantId, String keyword, String action, String result, int page, int size);

    /**
     * 统计满足条件的审计记录总数。
     *
     * @param tenantId 租户 ID（为空表示不限制）
     * @param keyword  模糊关键词（为空表示不限制）
     * @param action   动作精确匹配（为空表示不限制）
     * @param result   结果精确匹配（为空表示不限制）
     * @return 总记录数
     */
    long count(String tenantId, String keyword, String action, String result);

    /**
     * 查询租户下全部审计记录（用于导出审计包）。
     *
     * @param tenantId 租户 ID；为空表示不限制
     * @return 审计记录列表（按创建时间倒序）
     */
    List<AuditRecord> listAll(String tenantId);
}
