package com.eduagent.module.agent.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.module.agent.controller.admin.vo.MemoryItemRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryListRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryWritePolicyVO;
import com.eduagent.module.agent.convert.MemoryConvert;
import com.eduagent.module.agent.dal.dataobject.MemoryItemDO;
import com.eduagent.module.agent.enums.MemoryTypeEnum;
import com.eduagent.module.agent.manager.MemoryManager;
import com.eduagent.module.agent.service.MemoryService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 记忆中心服务实现：记忆条目真实落 MySQL，写入时执行置信度过滤、去重与冲突消解。
 *
 * <p>关键规则与旧实现一致：置信度低于 0.6 直接丢弃；同一用户同一 key 的长期记忆内容冲突时，
 * 旧条目归档、新条目以 CONFLICTED 状态入队等待人工裁决。</p>
 */
@Service
public class MemoryServiceImpl implements MemoryService {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 日期格式（无时间）。 */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 置信度阈值。 */
    private static final double CONFIDENCE_THRESHOLD = 0.6;

    /** 记忆管理器。 */
    private final MemoryManager memoryManager;

    /**
     * 构造函数，注入记忆管理器。
     *
     * @param memoryManager 记忆管理器
     */
    public MemoryServiceImpl(MemoryManager memoryManager) {
        this.memoryManager = memoryManager;
    }

    /**
     * 查询某用户的记忆，附带统计与写入策略。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param type     记忆类型，可为空
     * @return 记忆列表视图
     */
    @Override
    public MemoryListRespVO list(String tenantId, String userId, String type) {
        List<MemoryItemDO> items = memoryManager.listByUser(tenantId, userId);
        List<MemoryItemDO> filtered = items.stream()
                .filter(m -> type == null || type.isBlank() || type.equals(m.getType()))
                .toList();
        long longTerm = filtered.stream().filter(m -> MemoryTypeEnum.LONG_TERM.getLabel().equals(m.getType())).count();
        long episode = filtered.stream().filter(m -> MemoryTypeEnum.EPISODE.getLabel().equals(m.getType())).count();
        long conflicts = memoryManager.countConflicts(tenantId);
        MemoryWritePolicyVO writePolicy = new MemoryWritePolicyVO(CONFIDENCE_THRESHOLD, 0.92, 180, true);
        return new MemoryListRespVO(filtered.stream().map(MemoryConvert::toResp).toList(),
                filtered.size(), longTerm, episode, conflicts, writePolicy);
    }

    /**
     * 查询某租户下处于冲突状态的记忆。
     *
     * @param tenantId 租户 ID
     * @return 冲突记忆列表
     */
    @Override
    public List<MemoryItemRespVO> conflicts(String tenantId) {
        return memoryManager.listConflicts(tenantId).stream()
                .map(MemoryConvert::toResp).toList();
    }

    /**
     * 新增记忆：置信度过低不入库；内容冲突时旧条目归档、新条目挂起冲突。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param type       记忆类型
     * @param key        记忆键
     * @param content    记忆内容
     * @param confidence 置信度
     * @return 新增（或待裁决）的记忆视图
     */
    @Override
    public MemoryItemRespVO add(String tenantId, String userId, String type, String key, String content,
                                double confidence) {
        LocalDateTime now = LocalDateTime.now();
        MemoryItemDO item = new MemoryItemDO();
        item.setId(Ids.of("MEM"));
        item.setTenantId(tenantId);
        item.setUserId(userId);
        item.setType(type == null ? MemoryTypeEnum.LONG_TERM.getLabel() : type);
        item.setMemKey(key);
        item.setContent(content);
        item.setConfidence(confidence);
        item.setStatus("ACTIVE");
        item.setCreatedAt(now.format(TS));
        item.setExpiresAt(now.plusDays(180).format(DATE));
        item.setUseCount(0);
        // 置信度过低的记忆不进入存储，避免污染画像
        if (confidence < CONFIDENCE_THRESHOLD) {
            return MemoryConvert.toResp(item);
        }
        MemoryItemDO sameKey = memoryManager.findActiveLongTerm(userId, key);
        if (sameKey != null) {
            // 内容完全一致：视为重复写入，直接忽略
            if (content != null && content.equals(sameKey.getContent())) {
                return MemoryConvert.toResp(item);
            }
            // 内容冲突：旧条目归档，新条目以 CONFLICTED 入队等待人工确认
            sameKey.setStatus("ARCHIVED");
            memoryManager.update(sameKey);
            item.setStatus("CONFLICTED");
            memoryManager.insert(item);
            return MemoryConvert.toResp(item);
        }
        memoryManager.insert(item);
        return MemoryConvert.toResp(item);
    }

    /**
     * 删除指定记忆（逻辑删除）。
     *
     * @param id 记忆 ID
     */
    @Override
    public void delete(String id) {
        memoryManager.deleteById(id);
    }

    /**
     * 处理冲突记忆：keep 置为 ACTIVE，其余置为 ARCHIVED。
     *
     * @param id     记忆 ID
     * @param action 处置动作
     * @return 处置后的记忆；ID 不存在时返回 null
     */
    @Override
    public MemoryItemRespVO resolve(String id, String action) {
        MemoryItemDO item = memoryManager.findById(id);
        if (item == null) {
            return null;
        }
        item.setStatus("keep".equals(action) ? "ACTIVE" : "ARCHIVED");
        memoryManager.update(item);
        return MemoryConvert.toResp(item);
    }
}
