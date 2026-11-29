package com.eduagent.module.govern.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.govern.controller.admin.vo.EvalCreateRunReqVO;
import com.eduagent.module.govern.service.EvalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评测中心接口，路径与旧版完全一致：数据集、运行、详情、发起评测、门禁榜单与选项。
 */
@RestController
@RequestMapping("/api/v1/eval")
public class EvalController {

    /** 评测服务。 */
    private final EvalService evalService;

    /**
     * 构造函数。
     *
     * @param evalService 评测服务
     */
    public EvalController(EvalService evalService) {
        this.evalService = evalService;
    }

    /**
     * 查询评测数据集。
     *
     * @return 数据集列表
     */
    @GetMapping("/datasets")
    public ApiResult<List<Map<String, Object>>> datasets() {
        return ApiResult.ok(evalService.datasets());
    }

    /**
     * 查询评测运行列表。
     *
     * @return 运行列表
     */
    @GetMapping("/runs")
    public ApiResult<List<Map<String, Object>>> runs() {
        return ApiResult.ok(evalService.runs());
    }

    /**
     * 查询评测运行详情。
     *
     * @param id 运行 ID
     * @return 运行详情
     */
    @GetMapping("/runs/{id}")
    public ApiResult<Map<String, Object>> runDetail(@PathVariable String id) {
        return ApiResult.ok(evalService.runDetail(id));
    }

    /**
     * 发起评测。
     *
     * @param body 请求体
     * @return 新建运行
     */
    @PostMapping("/runs")
    public ApiResult<Map<String, Object>> createRun(@RequestBody(required = false) EvalCreateRunReqVO body) {
        Session session = RequestSupport.session();
        Map<String, Object> params = new LinkedHashMap<>();
        if (body != null) {
            params.put("datasetId", body.datasetId());
            params.put("model", body.model());
            params.put("promptVersion", body.promptVersion());
            // 前端表单使用 agentName，旧接口兼容 agent 字段
            params.put("agent", body.agentName() != null ? body.agentName() : body.agent());
            params.put("name", body.name());
        }
        return ApiResult.ok(evalService.createRun(params, session.tenantId(), session.userName()));
    }

    /**
     * 查询发布门禁榜单。
     *
     * @return 榜单
     */
    @GetMapping("/leaderboard")
    public ApiResult<Map<String, Object>> leaderboard() {
        return ApiResult.ok(evalService.leaderboard());
    }

    /**
     * 查询发起评测选项。
     *
     * @return 选项
     */
    @GetMapping("/options")
    public ApiResult<Map<String, Object>> options() {
        return ApiResult.ok(evalService.options());
    }
}
