package com.eduagent.module.teaching.service;

import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentWorkspaceRespVO;

/**
 * 智能组卷服务：组卷工作台、试卷生成与批改。
 */
public interface AssessmentService {

    /**
     * 查询组卷工作台数据。
     *
     * @return 工作台数据
     */
    AssessmentWorkspaceRespVO workspace();

    /**
     * 生成试卷并落库。
     *
     * @param req   组卷参数
     * @param actor 操作人
     * @return 试卷结构
     */
    AssessmentPaperRespVO paper(AssessmentPaperReqVO req, String actor);

    /**
     * 批改试卷并落库。
     *
     * @param req   批改参数
     * @param actor 操作人
     * @return 批改结果
     */
    AssessmentGradeRespVO grade(AssessmentGradeReqVO req, String actor);
}
