package com.eduagent.api.web;

import com.eduagent.common.ApiResult;
import com.eduagent.kernel.teaching.TeachingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AI 实训陪练接口分组：实训场景列表与陪练评分。
 *
 * <p>接口前缀：{@code /api/v1/training}。</p>
 * <p>鉴权要求：需登录（Bearer Token），方法内调用 {@code RequestSupport.session()} 强制校验登录态。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为场景或评分结果。</p>
 */
@RestController
@RequestMapping("/api/v1/training")
public class TrainingController {

    /** 教学服务，提供实训场景与评分能力。 */
    private final TeachingService teachingService;

    /**
     * 构造函数，注入教学服务。
     *
     * @param teachingService 教学服务
     */
    public TrainingController(TeachingService teachingService) {
        this.teachingService = teachingService;
    }

    /**
     * 查询实训场景列表。
     *
     * @return 场景数据
     */
    @GetMapping("/scenarios")
    public ApiResult<Map<String, Object>> scenarios() {
        // 强制校验登录态
        RequestSupport.session();
        return ApiResult.ok(teachingService.trainingScenarios());
    }

    /**
     * 对实训过程进行评分。
     *
     * @param body 可选请求体，含作答/操作记录等评分输入
     * @return 评分结果
     */
    @PostMapping("/evaluate")
    public ApiResult<Map<String, Object>> evaluate(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(teachingService.trainingEvaluate(body));
    }
}
