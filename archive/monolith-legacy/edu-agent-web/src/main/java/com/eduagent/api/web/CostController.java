package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.common.PageResult;
import com.eduagent.kernel.billing.BillingService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static com.eduagent.common.Maps.of;

/**
 * 成本与用量接口分组：用量汇总、明细分页、配额调整与 CSV 导出。
 *
 * <p>接口前缀：{@code /api/v1/cost}。</p>
 * <p>鉴权要求：需登录（Bearer Token）。<b>范围控制规则</b>：学生角色只能查看本租户数据
 * （tenantId 强制取会话值），其他角色可通过参数指定租户；不指定时表示全局。</p>
 * <p>返回结构约定：普通接口 {@code ApiResult<T>}；导出接口直接返回 CSV 字节流并带下载文件名。</p>
 */
@RestController
@RequestMapping("/api/v1/cost")
public class CostController {

    /** 计费服务，负责用量汇总、明细、配额与导出。 */
    private final BillingService billingService;

    /**
     * 构造函数，注入计费服务。
     *
     * @param billingService 计费服务
     */
    public CostController(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * 查询用量与成本汇总。
     *
     * @param days     统计窗口，单位：天，默认 14
     * @param tenantId 租户 ID（学生角色忽略该参数）
     * @return 汇总指标
     */
    @GetMapping("/summary")
    public ApiResult<Map<String, Object>> summary(@RequestParam(defaultValue = "14") int days,
                                                  @RequestParam(required = false) String tenantId) {
        Session session = RequestSupport.session();
        // 学生仅限本租户，其他角色按传入租户（可为空表示全局）
        String scope = "student".equals(session.role()) ? session.tenantId() : tenantId;
        return ApiResult.ok(billingService.summary(scope, days));
    }

    /**
     * 分页查询用量明细。
     *
     * @param page     页码，从 1 开始，默认 1
     * @param size     每页条数，默认 20
     * @param tenantId 租户 ID（学生角色忽略）
     * @param model    模型过滤（可选）
     * @return 分页结果
     */
    @GetMapping("/records")
    public ApiResult<PageResult<Map<String, Object>>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String model) {
        Session session = RequestSupport.session();
        // 同上：学生角色强制收敛到本租户，防止越权查看
        String scope = "student".equals(session.role()) ? session.tenantId() : tenantId;
        return ApiResult.ok(billingService.records(page, size, scope, model));
    }

    /**
     * 调整租户配额。
     *
     * @param body 请求体，读取 tenantId（默认当前租户）与 dailyLimit（每日 token 上限，默认 5000 万）
     * @return 更新后的配额信息
     */
    @PutMapping("/quota")
    public ApiResult<Map<String, Object>> updateQuota(@RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        // dailyLimit 单位为 token，默认 50,000,000
        return ApiResult.ok(billingService.updateQuota(RequestSupport.str(body, "tenantId", session.tenantId()),
                RequestSupport.longVal(body, "dailyLimit", 50_000_000L), session.userName()));
    }

    /**
     * 导出用量明细为 CSV 文件。
     *
     * @param tenantId 租户 ID（学生角色忽略）
     * @return CSV 字节流响应，文件名形如 usage-yyyy-MM-dd.csv
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String tenantId) {
        Session session = RequestSupport.session();
        // 与查询接口一致的范围收敛规则
        String scope = "student".equals(session.role()) ? session.tenantId() : tenantId;
        // 前置 BOM（\uFEFF）保证 Excel 正确识别 UTF-8 中文
        byte[] data = ("\uFEFF" + billingService.exportCsv(scope)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                // 触发浏览器下载并指定文件名（含当天日期）
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=usage-" + LocalDate.now() + ".csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(data);
    }
}
