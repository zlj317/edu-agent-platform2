package com.eduagent.module.govern.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.common.PageResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.govern.service.AuditService;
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
 * 审计接口，路径与旧版完全一致：列表、动作字典、统计、详情与导出。
 */
@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    /** 审计服务。 */
    private final AuditService auditService;

    /**
     * 构造函数。
     *
     * @param auditService 审计服务
     */
    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * 分页查询审计日志。
     *
     * @param page    页码
     * @param size    每页条数
     * @param keyword 关键词
     * @param action  动作
     * @param result  结果
     * @return 分页结果
     */
    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(@RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "20") int size,
                                                           @RequestParam(required = false) String keyword,
                                                           @RequestParam(required = false) String action,
                                                           @RequestParam(required = false) String result) {
        Session session = RequestSupport.session();
        return ApiResult.ok(auditService.query(session.tenantId(), keyword, action, result, page, size));
    }

    /**
     * 查询动作字典。
     *
     * @return 动作列表
     */
    @GetMapping("/actions")
    public ApiResult<List<String>> actions() {
        return ApiResult.ok(auditService.actions());
    }

    /**
     * 查询审计统计。
     *
     * @return 统计
     */
    @GetMapping("/stats")
    public ApiResult<Map<String, Object>> stats() {
        Session session = RequestSupport.session();
        return ApiResult.ok(auditService.stats(session.tenantId()));
    }

    /**
     * 查询审计详情。
     *
     * @param id 审计 ID
     * @return 详情
     */
    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResult.ok(auditService.detail(id));
    }

    /**
     * 导出审计 CSV。
     *
     * @return CSV 文件
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        Session session = RequestSupport.session();
        byte[] bytes = auditService.exportCsv(session.tenantId()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header("Content-Disposition",
                        "attachment; filename=\"audit-" + LocalDate.now() + ".csv\"")
                .body(bytes);
    }
}
