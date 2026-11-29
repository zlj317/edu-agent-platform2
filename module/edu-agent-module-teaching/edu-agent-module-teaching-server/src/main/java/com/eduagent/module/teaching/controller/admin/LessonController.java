package com.eduagent.module.teaching.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonWorkspaceRespVO;
import com.eduagent.module.teaching.service.LessonService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 智能备课接口：备课工作台与教案生成。
 *
 * <p>接口前缀与旧版完全一致：{@code /api/v1/lesson}。</p>
 */
@RestController
@RequestMapping("/api/v1/lesson")
public class LessonController {

    /** 智能备课服务。 */
    private final LessonService lessonService;

    /**
     * 构造函数，注入智能备课服务。
     *
     * @param lessonService 智能备课服务
     */
    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    /**
     * 查询备课工作台数据。
     *
     * @return 工作台数据
     */
    @GetMapping("/workspace")
    public ApiResult<LessonWorkspaceRespVO> workspace() {
        RequestSupport.session();
        return ApiResult.ok(lessonService.workspace());
    }

    /**
     * 生成教案并落库。
     *
     * @param body 可选请求体，含课程主题、模板、课时等生成参数
     * @return 生成的教案
     */
    @PostMapping("/generate")
    public ApiResult<LessonGenerateRespVO> generate(@RequestBody(required = false) LessonGenerateReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(lessonService.generate(body, session.userName()));
    }
}
