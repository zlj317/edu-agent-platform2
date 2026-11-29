package com.eduagent.module.govern.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.common.PageResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.govern.controller.admin.vo.CostQuotaUpdateReqVO;
import com.eduagent.module.govern.service.CostService;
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

/**
 * 成本与用量接口，路径与旧版完全一致：summary / records / quota / export。
 */
@RestController
@RequestMapping("/api/v1/cost")
public class CostController {

    /** 成本服务。 */
    private final CostService costService;

    /**
     * 构造函数。
     *
     * @param costService 成本服务
     */
    public CostController(CostService costService) {
        this.costService = costService;
    }

    /**
     * 查询成本汇总。
     *
     * @param days 统计周期天数
     * @return 汇总
     */
    @GetMapping("/summary")
    public ApiResult<Map<String, Object>> summary(@RequestParam(defaultValue = "7") int days) {
        Session session = RequestSupport.session();
        return ApiResult.ok(costService.summary(session.tenantId(), days));
    }

    /**
     * 分页查询用量明细。
     *
     * @param page     页码
     * @param size     每页条数
     * @param tenantId 租户过滤
     * @param model    模型过滤
     * @return 分页结果
     */
    @GetMapping("/records")
    public ApiResult<PageResult<Map<String, Object>>> records(@RequestParam(defaultValue = "1") int page,
                                                              @RequestParam(defaultValue = "20") int size,
                                                              @RequestParam(required = false) String tenantId,
                                                              @RequestParam(required = false) String model) {
        return ApiResult.ok(costService.records(page, size, tenantId, model));
    }

    /**
     * 调整租户 Token 配额。
     *
     * @param body 请求体
     * @return 更新结果
     */
    @PutMapping("/quota")
    public ApiResult<Map<String, Object>> quota(@RequestBody CostQuotaUpdateReqVO body) {
        Session session = RequestSupport.session();
        if (body == null || body.tenantId() == null) {
            throw new IllegalArgumentException("tenantId 不能为空");
        }
        long limit = body.dailyLimit() == null ? 0L : body.dailyLimit();
        return ApiResult.ok(costService.updateQuota(body.tenantId(), limit, session.userName()));
    }

    /**
     * 导出用量 CSV。
     *
     * @param tenantId 租户过滤
     * @return CSV 文件
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String tenantId) {
        byte[] bytes = costService.exportCsv(tenantId).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header("Content-Disposition",
                        "attachment; filename=\"usage-" + LocalDate.now() + ".csv\"")
                .body(bytes);
    }
}
