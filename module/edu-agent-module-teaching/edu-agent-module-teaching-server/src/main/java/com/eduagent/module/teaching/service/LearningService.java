package com.eduagent.module.teaching.service;

import com.eduagent.module.teaching.controller.admin.vo.InterventionReqVO;
import com.eduagent.module.teaching.controller.admin.vo.InterventionRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningOverviewRespVO;

/**
 * 学情诊断服务：学情总览与教学干预方案。
 */
public interface LearningService {

    /**
     * 查询学情诊断总览。
     *
     * @return 学情总览
     */
    LearningOverviewRespVO overview();

    /**
     * 生成教学干预方案并落库。
     *
     * @param req   请求参数
     * @param actor 操作人
     * @return 干预方案
     */
    InterventionRespVO intervention(InterventionReqVO req, String actor);
}
