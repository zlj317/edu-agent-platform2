package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.eval.EvalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 评测中心接口分组：评测数据集、评测任务（运行）、榜单与选项。
 *
 * <p>接口前缀：{@code /api/v1/eval}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；创建评测任务时记录租户与操作人。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，data 为数据集/任务/榜单信息。</p>
 */
@RestController
@RequestMapping("/api/v1/eval")
public class EvalController {

    /** 评测服务，负责数据集、评测运行与榜单数据。 */
    private final EvalService evalService;

    /**
     * 构造函数，注入评测服务。
     *
     * @param evalService 评测服务
     */
    public EvalController(EvalService evalService) {
        this.evalService = evalService;
    }

    /**
     * 查询评测数据集列表。
     *
     * @return 数据集列表
     */
    @GetMapping("/datasets")
    public ApiResult<List<Map<String, Object>>> datasets() {
        return ApiResult.ok(evalService.datasets());
    }

    /**
     * 查询评测任务（运行）列表。
     *
     * @return 评测任务列表
     */
    @GetMapping("/runs")
    public ApiResult<List<Map<String, Object>>> runs() {
        return ApiResult.ok(evalService.runs());
    }

    /**
     * 查询单次评测任务详情（含指标明细）。
     *
     * @param id 评测任务 ID
     * @return 任务详情
     */
    @GetMapping("/runs/{id}")
    public ApiResult<Map<String, Object>> runDetail(@PathVariable String id) {
        return ApiResult.ok(evalService.runDetail(id));
    }

    /**
     * 创建并启动一次评测任务。
     *
     * @param body 请求体，包含数据集、模型、参数等评测配置
     * @return 新建的评测任务
     */
    @PostMapping("/runs")
    public ApiResult<Map<String, Object>> createRun(@RequestBody Map<String, Object> body) {
        // 评测归属租户并记录发起人，便于结果隔离与追溯
        Session session = RequestSupport.session();
        return ApiResult.ok(evalService.createRun(body, session.tenantId(), session.userName()));
    }

    /**
     * 查询模型评测榜单。
     *
     * @return 榜单数据
     */
    @GetMapping("/leaderboard")
    public ApiResult<Map<String, Object>> leaderboard() {
        return ApiResult.ok(evalService.leaderboard());
    }

    /**
     * 查询评测表单选项（数据集、模型、指标等）。
     *
     * @return 选项集合
     */
    @GetMapping("/options")
    public ApiResult<Map<String, Object>> options() {
        return ApiResult.ok(evalService.options());
    }
}
