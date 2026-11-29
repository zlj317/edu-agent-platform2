package com.eduagent.module.chat.convert;

import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;

/**
 * 链路轨迹转换器：DO → 展示 VO。
 */
public final class TraceConvert {

    /** 工具类禁止实例化。 */
    private TraceConvert() {
    }

    /**
     * 轨迹 DO → VO。
     *
     * @param step 轨迹 DO
     * @return 轨迹视图
     */
    public static TraceStepRespVO toResp(TraceStepDO step) {
        return new TraceStepRespVO(step.getId(), step.getTraceId(), step.getConversationId(),
                step.getStepNo(), step.getType(), step.getName(), step.getInput(), step.getOutput(),
                step.getDurationMs(), step.getStatus(), step.getCreatedAt());
    }
}
