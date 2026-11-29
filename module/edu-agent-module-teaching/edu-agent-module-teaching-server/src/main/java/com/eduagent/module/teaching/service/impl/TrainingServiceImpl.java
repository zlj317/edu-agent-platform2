package com.eduagent.module.teaching.service.impl;

import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingScenariosRespVO;
import com.eduagent.module.teaching.manager.TrainingManager;
import com.eduagent.module.teaching.service.TrainingService;
import org.springframework.stereotype.Service;

/**
 * AI 实训陪练服务实现：委托 {@link TrainingManager} 完成场景读取、评分与统计。
 */
@Service
public class TrainingServiceImpl implements TrainingService {

    /** 实训管理器。 */
    private final TrainingManager trainingManager;

    /**
     * 构造函数，注入实训管理器。
     *
     * @param trainingManager 实训管理器
     */
    public TrainingServiceImpl(TrainingManager trainingManager) {
        this.trainingManager = trainingManager;
    }

    /**
     * 查询实训场景库、最近历史与统计。
     *
     * @return 场景响应
     */
    @Override
    public TrainingScenariosRespVO scenarios() {
        return trainingManager.scenarios();
    }

    /**
     * 执行实训评分并落库。
     *
     * @param req   请求参数
     * @param actor 学员
     * @return 评分结果
     */
    @Override
    public TrainingEvaluateRespVO evaluate(TrainingEvaluateReqVO req, String actor) {
        return trainingManager.evaluate(req, actor);
    }
}
