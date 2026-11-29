package com.eduagent.module.chat.convert;

import com.eduagent.module.chat.controller.admin.vo.UsageRecordRespVO;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;

/**
 * 用量流水转换器：DO → 展示 VO，金额由微元折算为元并保留两位小数。
 */
public final class UsageConvert {

    /** 工具类禁止实例化。 */
    private UsageConvert() {
    }

    /**
     * 用量 DO → VO。
     *
     * @param record 用量 DO
     * @return 用量视图
     */
    public static UsageRecordRespVO toResp(UsageRecordDO record) {
        long prompt = record.getPromptTokens() == null ? 0L : record.getPromptTokens();
        long completion = record.getCompletionTokens() == null ? 0L : record.getCompletionTokens();
        long costMicros = record.getCostMicros() == null ? 0L : record.getCostMicros();
        return new UsageRecordRespVO(record.getId(), record.getTenantId(), record.getAppId(), record.getModel(),
                prompt, completion, prompt + completion, costMicros,
                Math.round(costMicros / 10000.0) / 100.0, record.getCreatedAt());
    }
}
