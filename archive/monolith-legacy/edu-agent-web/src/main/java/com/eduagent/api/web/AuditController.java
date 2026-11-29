package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.common.PageResult;
import com.eduagent.kernel.audit.AuditService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 审计日志接口分组：分页查询、动作字典、统计、详情与 CSV 导出。
 *
 * <p>接口前缀：{@code /api/v1/audit}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；查询、统计与导出均限定在当前会话租户范围内。</p>
 * <p>返回结构约定：列表为 {@code ApiResult<PageResult<T>>}；导出接口返回 CSV 字节流。</p>
 */
@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    /** 审计服务，负责日志查询、统计与导出。 */
    private final AuditService auditService;

    /**
     * 构造函数，注入审计服务。
     *
     * @param auditService 审计服务
     */
    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * 分页查询审计日志。
     *
     * @param page    页码，从 1 开始，默认 1
     * @param size    每页条数，默认 20
     * @param keyword 关键词过滤（可选）
     * @param action  动作过滤（可选）
     * @param result  结果过滤（可选，如 success/fail）
     * @return 分页审计日志
     */
    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> query(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String result) {
        Session session = RequestSupport.session();
        // 查询范围锁定当前租户，防止跨租户查看审计数据
        return ApiResult.ok(auditService.query(session.tenantId(), keyword, action, result, page, size));
    }

    /**
     * 查询审计动作字典（用于筛选项）。
     *
     * @return 动作列表
     */
    @GetMapping("/actions")
    public ApiResult<List<String>> actions() {
        return ApiResult.ok(auditService.actions());
    }

    /**
     * 查询当前租户的审计统计。
     *
     * @return 统计指标
     */
    @GetMapping("/stats")
    public ApiResult<Map<String, Object>> stats() {
        Session session = RequestSupport.session();
        return ApiResult.ok(auditService.stats(session.tenantId()));
    }

    /**
     * 查询单条审计日志详情。
     *
     * @param id 日志 ID
     * @return 日志详情
     */
    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResult.ok(auditService.detail(id));
    }

    /**
     * 导出当前租户审计日志为 CSV。
     *
     * @return CSV 字节流响应，文件名形如 audit-yyyy-MM-dd.csv
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        Session session = RequestSupport.session();
        // 前置 BOM 保证 Excel 正确解析 UTF-8 中文
        byte[] data = ("\uFEFF" + auditService.exportCsv(session.tenantId()))
                .getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                // 触发下载并指定文件名（含当天日期）
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=audit-" + LocalDate.now() + ".csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(data);
    }
}
