package com.eduagent.api.web;

import com.eduagent.common.ApiResult;
import com.eduagent.kernel.teaching.TeachingStudioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 智能组卷接口分组：组卷工作台、试卷生成与主观题批改。
 *
 * <p>接口前缀：{@code /api/v1/assessment}。</p>
 * <p>鉴权要求：需登录（Bearer Token），方法内调用 {@code RequestSupport.session()} 强制校验登录态。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为工作台数据、试卷或批改结果。</p>
 */
@RestController
@RequestMapping("/api/v1/assessment")
public class AssessmentController {

    /** 教学工作台服务，提供组卷与批改能力。 */
    private final TeachingStudioService studioService;

    /**
     * 构造函数，注入教学工作台服务。
     *
     * @param studioService 教学工作台服务
     */
    public AssessmentController(TeachingStudioService studioService) {
        this.studioService = studioService;
    }

    /**
     * 查询组卷工作台数据。
     *
     * @return 工作台数据
     */
    @GetMapping("/workspace")
    public ApiResult<Map<String, Object>> workspace() {
        // 强制校验登录态
        RequestSupport.session();
        return ApiResult.ok(studioService.assessmentWorkspace());
    }

    /**
     * 生成试卷。
     *
     * @param body 可选请求体，含知识点、题型、难度分布等组卷参数
     * @return 生成的试卷
     */
    @PostMapping("/paper")
    public ApiResult<Map<String, Object>> paper(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(studioService.generatePaper(body));
    }

    /**
     * 批改试卷/主观题。
     *
     * @param body 可选请求体，含待批改作答内容与评分标准
     * @return 批改结果
     */
    @PostMapping("/grade")
    public ApiResult<Map<String, Object>> grade(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(studioService.grade(body));
    }
}
