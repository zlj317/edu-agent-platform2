package com.eduagent.module.agent.service;

import com.eduagent.module.agent.controller.admin.vo.MemoryItemRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryListRespVO;

import java.util.List;

/**
 * 记忆中心服务接口：记忆查询、写入、删除与冲突处理。
 */
public interface MemoryService {

    /**
     * 查询某用户在指定租户下的记忆，并附带统计与写入策略。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param type     记忆类型，可为空
     * @return 记忆列表视图
     */
    MemoryListRespVO list(String tenantId, String userId, String type);

    /**
     * 查询某租户下的冲突记忆。
     *
     * @param tenantId 租户 ID
     * @return 冲突记忆列表
     */
    List<MemoryItemRespVO> conflicts(String tenantId);

    /**
     * 新增一条记忆。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param type       记忆类型
     * @param key        记忆键
     * @param content    记忆内容
     * @param confidence 置信度
     * @return 新增（或冲突挂起）的记忆
     */
    MemoryItemRespVO add(String tenantId, String userId, String type, String key, String content,
                         double confidence);

    /**
     * 删除指定记忆。
     *
     * @param id 记忆 ID
     */
    void delete(String id);

    /**
     * 处理冲突记忆：keep 保留，其余归档。
     *
     * @param id     记忆 ID
     * @param action 处置动作
     * @return 处置后的记忆；ID 不存在时返回 null
     */
    MemoryItemRespVO resolve(String id, String action);
}
