package com.eduagent.module.teaching.service;

import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonWorkspaceRespVO;

/**
 * 智能备课服务：备课工作台与教案生成。
 */
public interface LessonService {

    /**
     * 查询备课工作台数据。
     *
     * @return 工作台数据
     */
    LessonWorkspaceRespVO workspace();

    /**
     * 生成教案并落库。
     *
     * @param req   生成参数
     * @param actor 操作人
     * @return 教案结构
     */
    LessonGenerateRespVO generate(LessonGenerateReqVO req, String actor);
}
