package com.eduagent.module.teaching.service;

import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingScenariosRespVO;

/**
 * AI 实训陪练服务：场景库与实训评分。
 */
public interface TrainingService {

    /**
     * 查询实训场景库、最近历史与统计。
     *
     * @return 场景响应
     */
    TrainingScenariosRespVO scenarios();

    /**
     * 执行实训评分并落库。
     *
     * @param req   请求参数
     * @param actor 学员（当前登录用户）
     * @return 评分结果
     */
    TrainingEvaluateRespVO evaluate(TrainingEvaluateReqVO req, String actor);
}
