package com.eduagent.module.teaching.service;

import com.eduagent.module.teaching.controller.admin.vo.LearningPathOverviewRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanRespVO;

/**
 * 个性化学习路径服务：路径总览与路径规划。
 */
public interface LearningPathService {

    /**
     * 查询学习路径总览。
     *
     * @return 总览数据
     */
    LearningPathOverviewRespVO overview();

    /**
     * 生成个性化学习路径并落库。
     *
     * @param req   路径参数
     * @param actor 操作人
     * @return 学习路径
     */
    LearningPathPlanRespVO plan(LearningPathPlanReqVO req, String actor);
}
