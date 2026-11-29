package com.eduagent.module.teaching.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentWorkspaceRespVO;
import com.eduagent.module.teaching.service.AssessmentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 智能组卷接口：组卷工作台、试卷生成与批改。
 *
 * <p>接口前缀与旧版完全一致：{@code /api/v1/assessment}。</p>
 */
@RestController
@RequestMapping("/api/v1/assessment")
public class AssessmentController {

    /** 智能组卷服务。 */
    private final AssessmentService assessmentService;

    /**
     * 构造函数，注入智能组卷服务。
     *
     * @param assessmentService 智能组卷服务
     */
    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    /**
     * 查询组卷工作台数据。
     *
     * @return 工作台数据
     */
    @GetMapping("/workspace")
    public ApiResult<AssessmentWorkspaceRespVO> workspace() {
        RequestSupport.session();
        return ApiResult.ok(assessmentService.workspace());
    }

    /**
     * 生成试卷并落库。
     *
     * @param body 可选请求体，含知识点、题量、时长与难度取向
     * @return 生成的试卷
     */
    @PostMapping("/paper")
    public ApiResult<AssessmentPaperRespVO> paper(@RequestBody(required = false) AssessmentPaperReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(assessmentService.paper(body, session.userName()));
    }

    /**
     * 批改试卷并落库。
     *
     * @param body 可选请求体，含试卷 ID；缺省时按组卷参数现场生成
     * @return 批改结果
     */
    @PostMapping("/grade")
    public ApiResult<AssessmentGradeRespVO> grade(@RequestBody(required = false) AssessmentGradeReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(assessmentService.grade(body, session.userName()));
    }
}
