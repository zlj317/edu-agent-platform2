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
 * 学习路径接口分组：路径总览与个性化路径规划。
 *
 * <p>接口前缀：{@code /api/v1/path}。</p>
 * <p>鉴权要求：需登录（Bearer Token），方法内调用 {@code RequestSupport.session()} 强制校验登录态。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为路径总览或生成的路径方案。</p>
 */
@RestController
@RequestMapping("/api/v1/path")
public class LearningPathController {

    /** 教学工作台服务，提供学习路径规划能力。 */
    private final TeachingStudioService studioService;

    /**
     * 构造函数，注入教学工作台服务。
     *
     * @param studioService 教学工作台服务
     */
    public LearningPathController(TeachingStudioService studioService) {
        this.studioService = studioService;
    }

    /**
     * 查询学习路径总览。
     *
     * @return 路径总览数据
     */
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        // 强制校验登录态
        RequestSupport.session();
        return ApiResult.ok(studioService.pathOverview());
    }

    /**
     * 生成个性化学习路径。
     *
     * @param body 可选请求体，含目标、基础水平、时间约束等规划参数
     * @return 生成的学习路径
     */
    @PostMapping("/plan")
    public ApiResult<Map<String, Object>> plan(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(studioService.generatePath(body));
    }
}
