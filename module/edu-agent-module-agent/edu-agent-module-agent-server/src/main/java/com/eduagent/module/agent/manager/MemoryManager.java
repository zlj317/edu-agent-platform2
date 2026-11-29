package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.agent.dal.dataobject.MemoryItemDO;
import com.eduagent.module.agent.dal.mapper.MemoryItemMapper;
import com.eduagent.module.agent.enums.MemoryTypeEnum;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 记忆中心管理器：承载记忆条目的数据库读写与冲突判定查询。
 *
 * <p>Key 冲突判定只看未归档的长期记忆，与写入流程保持一致；
 * 冲突计数与冲突列表均按租户过滤，避免跨租户串数据。</p>
 */
@Component
public class MemoryManager {

    /** 冲突状态。 */
    private static final String STATUS_CONFLICTED = "CONFLICTED";

    /** 归档状态。 */
    private static final String STATUS_ARCHIVED = "ARCHIVED";

    /** 记忆条目 Mapper。 */
    private final MemoryItemMapper memoryItemMapper;

    /**
     * 构造函数，注入记忆 Mapper。
     *
     * @param memoryItemMapper 记忆 Mapper
     */
    public MemoryManager(MemoryItemMapper memoryItemMapper) {
        this.memoryItemMapper = memoryItemMapper;
    }

    /**
     * 查询某用户的全部记忆，按创建时间倒序、ID 升序。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 记忆 DO 列表
     */
    public List<MemoryItemDO> listByUser(String tenantId, String userId) {
        return memoryItemMapper.selectList(new LambdaQueryWrapper<MemoryItemDO>()
                .eq(MemoryItemDO::getTenantId, tenantId)
                .eq(MemoryItemDO::getUserId, userId)
                .orderByDesc(MemoryItemDO::getCreatedAt)
                .orderByAsc(MemoryItemDO::getId));
    }

    /**
     * 统计某租户下处于冲突状态的记忆数量。
     *
     * @param tenantId 租户 ID
     * @return 冲突数量
     */
    public long countConflicts(String tenantId) {
        Long count = memoryItemMapper.selectCount(new LambdaQueryWrapper<MemoryItemDO>()
                .eq(MemoryItemDO::getTenantId, tenantId)
                .eq(MemoryItemDO::getStatus, STATUS_CONFLICTED));
        return count == null ? 0L : count;
    }

    /**
     * 查询某租户下处于冲突状态的记忆。
     *
     * @param tenantId 租户 ID
     * @return 冲突记忆 DO 列表
     */
    public List<MemoryItemDO> listConflicts(String tenantId) {
        return memoryItemMapper.selectList(new LambdaQueryWrapper<MemoryItemDO>()
                .eq(MemoryItemDO::getTenantId, tenantId)
                .eq(MemoryItemDO::getStatus, STATUS_CONFLICTED));
    }

    /**
     * 查找与指定用户、记忆键冲突的未归档长期记忆。
     *
     * @param userId 用户 ID
     * @param key    记忆键
     * @return 命中的记忆 DO；不存在时返回 null
     */
    public MemoryItemDO findActiveLongTerm(String userId, String key) {
        return memoryItemMapper.selectOne(new LambdaQueryWrapper<MemoryItemDO>()
                .eq(MemoryItemDO::getUserId, userId)
                .eq(MemoryItemDO::getMemKey, key)
                .eq(MemoryItemDO::getType, MemoryTypeEnum.LONG_TERM.getLabel())
                .ne(MemoryItemDO::getStatus, STATUS_ARCHIVED)
                .last("LIMIT 1"));
    }

    /**
     * 按 ID 查询记忆。
     *
     * @param id 记忆 ID
     * @return 记忆 DO；不存在时返回 null
     */
    public MemoryItemDO findById(String id) {
        return memoryItemMapper.selectById(id);
    }

    /**
     * 新增记忆。
     *
     * @param item 记忆 DO
     */
    public void insert(MemoryItemDO item) {
        memoryItemMapper.insert(item);
    }

    /**
     * 按主键更新记忆。
     *
     * @param item 记忆 DO
     */
    public void update(MemoryItemDO item) {
        memoryItemMapper.updateById(item);
    }

    /**
     * 按 ID 删除记忆。
     *
     * @param id 记忆 ID
     */
    public void deleteById(String id) {
        memoryItemMapper.deleteById(id);
    }
}
