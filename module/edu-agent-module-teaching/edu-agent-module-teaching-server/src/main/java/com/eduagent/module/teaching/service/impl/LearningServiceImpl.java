package com.eduagent.module.teaching.service.impl;

import com.eduagent.module.teaching.controller.admin.vo.InterventionReqVO;
import com.eduagent.module.teaching.controller.admin.vo.InterventionRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningOverviewRespVO;
import com.eduagent.module.teaching.manager.TeachingAnalyticsManager;
import com.eduagent.module.teaching.service.LearningService;
import org.springframework.stereotype.Service;

/**
 * 学情诊断服务实现：委托 {@link TeachingAnalyticsManager} 完成真实聚合与方案落库。
 */
@Service
public class LearningServiceImpl implements LearningService {

    /** 学情分析管理器。 */
    private final TeachingAnalyticsManager analyticsManager;

    /**
     * 构造函数，注入学情分析管理器。
     *
     * @param analyticsManager 学情分析管理器
     */
    public LearningServiceImpl(TeachingAnalyticsManager analyticsManager) {
        this.analyticsManager = analyticsManager;
    }

    /**
     * 查询学情诊断总览。
     *
     * @return 学情总览
     */
    @Override
    public LearningOverviewRespVO overview() {
        return analyticsManager.overview();
    }

    /**
     * 生成教学干预方案并落库。
     *
     * @param req   请求参数
     * @param actor 操作人
     * @return 干预方案
     */
    @Override
    public InterventionRespVO intervention(InterventionReqVO req, String actor) {
        return analyticsManager.intervene(req, actor);
    }
}
