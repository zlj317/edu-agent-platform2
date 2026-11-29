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
 * 学情诊断接口分组：班级学情总览与教学干预建议。
 *
 * <p>接口前缀：{@code /api/v1/learning}。</p>
 * <p>鉴权要求：需登录（Bearer Token），方法内调用 {@code RequestSupport.session()} 强制校验登录态。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为学情或干预方案。</p>
 */
@RestController
@RequestMapping("/api/v1/learning")
public class LearningController {

    /** 教学服务，提供学情诊断与干预建议。 */
    private final TeachingService teachingService;

    /**
     * 构造函数，注入教学服务。
     *
     * @param teachingService 教学服务
     */
    public LearningController(TeachingService teachingService) {
        this.teachingService = teachingService;
    }

    /**
     * 查询学情诊断总览。
     *
     * @return 学情总览数据
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        // 强制校验登录态（未登录抛 401）
        RequestSupport.session();
        return ApiResult.ok(teachingService.learningOverview());
    }

    /**
     * 生成教学干预建议。
     *
     * @param body 可选请求体，含干预条件参数
     * @return 干预方案
     */
    @PostMapping("/intervention")
    public ApiResult<Map<String, Object>> intervention(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(teachingService.intervention(body));
    }
}
