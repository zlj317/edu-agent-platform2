package com.eduagent.module.teaching.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathOverviewRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanRespVO;
import com.eduagent.module.teaching.service.LearningPathService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学习路径接口：路径总览与个性化路径规划。
 *
 * <p>接口前缀与旧版完全一致：{@code /api/v1/path}。</p>
 */
@RestController
@RequestMapping("/api/v1/path")
public class LearningPathController {

    /** 学习路径服务。 */
    private final LearningPathService learningPathService;

    /**
     * 构造函数，注入学习路径服务。
     *
     * @param learningPathService 学习路径服务
     */
    public LearningPathController(LearningPathService learningPathService) {
        this.learningPathService = learningPathService;
    }

    /**
     * 查询学习路径总览。
     *
     * @return 路径总览数据
     */
    @GetMapping("/overview")
    public ApiResult<LearningPathOverviewRespVO> overview() {
        RequestSupport.session();
        return ApiResult.ok(learningPathService.overview());
    }

    /**
     * 生成个性化学习路径并落库。
     *
     * @param body 可选请求体，含学员、目标岗位、班级与周期
     * @return 生成的学习路径
     */
    @PostMapping("/plan")
    public ApiResult<LearningPathPlanRespVO> plan(@RequestBody(required = false) LearningPathPlanReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(learningPathService.plan(body, session.userName()));
    }
}
