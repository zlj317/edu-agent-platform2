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
 * 智能备课接口分组：备课工作台与教案生成。
 *
 * <p>接口前缀：{@code /api/v1/lesson}。</p>
 * <p>鉴权要求：需登录（Bearer Token），方法内调用 {@code RequestSupport.session()} 强制校验登录态。</p>
 * <p>返回结构约定：{@code ApiResult<Map>}，data 为备课工作台数据或生成的教案。</p>
 */
@RestController
@RequestMapping("/api/v1/lesson")
public class LessonController {

    /** 教学工作台服务，提供备课工作台与教案生成。 */
    private final TeachingStudioService studioService;

    /**
     * 构造函数，注入教学工作台服务。
     *
     * @param studioService 教学工作台服务
     */
    public LessonController(TeachingStudioService studioService) {
        this.studioService = studioService;
    }

    /**
     * 查询备课工作台数据。
     *
     * @return 工作台数据
     */
    @GetMapping("/workspace")
    public ApiResult<Map<String, Object>> workspace() {
        // 强制校验登录态
        RequestSupport.session();
        return ApiResult.ok(studioService.lessonWorkspace());
    }

    /**
     * 生成教案。
     *
     * @param body 可选请求体，含课程主题、学情、课时等生成参数
     * @return 生成的教案
     */
    @PostMapping("/generate")
    public ApiResult<Map<String, Object>> generate(@RequestBody(required = false) Map<String, Object> body) {
        RequestSupport.session();
        return ApiResult.ok(studioService.generateLesson(body));
    }
}
