package com.eduagent.module.agent.convert;

import com.eduagent.module.agent.controller.admin.vo.MemoryItemRespVO;
import com.eduagent.module.agent.dal.dataobject.MemoryItemDO;

/**
 * 记忆对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class MemoryConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private MemoryConvert() {
    }

    /**
     * 转换为记忆条目视图。
     *
     * @param item 记忆 DO
     * @return 记忆视图
     */
    public static MemoryItemRespVO toResp(MemoryItemDO item) {
        return new MemoryItemRespVO(item.getId(), item.getTenantId(), item.getUserId(), item.getType(),
                item.getMemKey(), item.getContent(),
                item.getConfidence() == null ? 0.0 : item.getConfidence(),
                item.getStatus(), item.getCreatedAt(), item.getExpiresAt(),
                item.getUseCount() == null ? 0 : item.getUseCount());
    }
}
