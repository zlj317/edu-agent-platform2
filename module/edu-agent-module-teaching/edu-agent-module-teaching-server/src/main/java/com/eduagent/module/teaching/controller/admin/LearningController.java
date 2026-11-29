package com.eduagent.module.teaching.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.InterventionReqVO;
import com.eduagent.module.teaching.controller.admin.vo.InterventionRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningOverviewRespVO;
import com.eduagent.module.teaching.service.LearningService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学情诊断接口：班级学情总览与教学干预建议。
 *
 * <p>接口前缀与旧版完全一致：{@code /api/v1/learning}；返回字段不变，Controller 只做会话校验与转发。</p>
 */
@RestController
@RequestMapping("/api/v1/learning")
public class LearningController {

    /** 学情诊断服务。 */
    private final LearningService learningService;

    /**
     * 构造函数，注入学情诊断服务。
     *
     * @param learningService 学情诊断服务
     */
    public LearningController(LearningService learningService) {
        this.learningService = learningService;
    }

    /**
     * 查询学情诊断总览。
     *
     * @return 学情总览
     */
    @GetMapping("/overview")
    public ApiResult<LearningOverviewRespVO> overview() {
        // 强制校验登录态（未登录抛 401），与旧版一致
        RequestSupport.session();
        return ApiResult.ok(learningService.overview());
    }

    /**
     * 生成教学干预建议并落库。
     *
     * @param body 可选请求体，含目标班级与聚焦知识点
     * @return 干预方案
     */
    @PostMapping("/intervention")
    public ApiResult<InterventionRespVO> intervention(@RequestBody(required = false) InterventionReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(learningService.intervention(body, session.userName()));
    }
}
