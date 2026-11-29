package com.eduagent.module.teaching.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.LearningOverviewRespVO;
import com.eduagent.module.teaching.service.LearningService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学情 App 端接口：面向学生/教师提供只读学情总览。
 */
@RestController
@RequestMapping("/api/v1/app/learning")
public class AppLearningController {

    /** 学情诊断服务。 */
    private final LearningService learningService;

    /**
     * 构造函数。
     *
     * @param learningService 学情诊断服务
     */
    public AppLearningController(LearningService learningService) {
        this.learningService = learningService;
    }

    /**
     * 查询学情诊断总览。
     *
     * @return 学情总览
     */
    @GetMapping("/overview")
    public ApiResult<LearningOverviewRespVO> overview() {
        RequestSupport.session();
        return ApiResult.ok(learningService.overview());
    }
}
