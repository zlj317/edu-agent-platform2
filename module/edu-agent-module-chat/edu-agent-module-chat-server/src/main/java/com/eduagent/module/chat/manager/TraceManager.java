package com.eduagent.module.chat.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import com.eduagent.module.chat.config.ChatProperties;
import com.eduagent.module.chat.dal.dataobject.TraceStepDO;
import com.eduagent.module.chat.dal.mapper.TraceStepMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 链路轨迹管理器：真实写入 trace_step，并支持按会话 / 链路 / 最近记录查询。
 *
 * <p>轨迹是 Observability 页面的数据来源，步骤耗时与状态由运行时实时采集；
 * 写库失败时仅降级记录日志，不阻断对话主流程。</p>
 */
@Component
public class TraceManager {

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 轨迹 Mapper。 */
    private final TraceStepMapper traceStepMapper;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /** 配置项。 */
    private final ChatProperties properties;

    /**
     * 构造函数，注入 Mapper、指标注册表与配置。
     *
     * @param traceStepMapper 轨迹 Mapper
     * @param metrics         运行时指标注册表
     * @param properties      配置项
     */
    public TraceManager(TraceStepMapper traceStepMapper, RuntimeMetricsRegistry metrics, ChatProperties properties) {
        this.traceStepMapper = traceStepMapper;
        this.metrics = metrics;
        this.properties = properties;
    }

    /**
     * 写入一条链路步骤。
     *
     * @param traceId        链路 ID
     * @param conversationId 会话 ID
     * @param stepNo         步骤序号
     * @param type           步骤类型
     * @param name           步骤名称
     * @param input          输入摘要
     * @param output         输出摘要
     * @param durationMs     耗时（毫秒）
     * @param status         状态
     */
    public void record(String traceId, String conversationId, int stepNo, String type, String name,
                       String input, String output, long durationMs, String status) {
        TraceStepDO step = new TraceStepDO();
        step.setId(Ids.of("TR"));
        step.setTraceId(traceId);
        step.setConversationId(conversationId);
        step.setStepNo(stepNo);
        step.setType(type);
        step.setName(name);
        step.setInput(input);
        step.setOutput(output);
        step.setDurationMs(durationMs);
        step.setStatus(status);
        step.setCreatedAt(LocalDateTime.now().format(TS));
        try {
            traceStepMapper.insert(step);
        } catch (Exception e) {
            // 轨迹写入失败不应影响对话本身，记录指标后放行
            metrics.record("agent-runtime", 0, false);
        }
    }

    /**
     * 查询某会话的全部轨迹，按步骤号升序。
     *
     * @param conversationId 会话 ID
     * @return 轨迹列表
     */
    public List<TraceStepDO> listByConversation(String conversationId) {
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .eq(TraceStepDO::getConversationId, conversationId)
                .orderByAsc(TraceStepDO::getStepNo));
    }

    /**
     * 查询某链路的全部轨迹，按步骤号升序。
     *
     * @param traceId 链路 ID
     * @return 轨迹列表
     */
    public List<TraceStepDO> listByTraceId(String traceId) {
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .eq(TraceStepDO::getTraceId, traceId)
                .orderByAsc(TraceStepDO::getStepNo));
    }

    /**
     * 查询最近若干条轨迹，按创建时间倒序。
     *
     * @param limit 返回条数上限（夹在 1~100）
     * @return 轨迹列表
     */
    public List<TraceStepDO> recent(int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        return traceStepMapper.selectList(new LambdaQueryWrapper<TraceStepDO>()
                .orderByDesc(TraceStepDO::getCreatedAt)
                .orderByDesc(TraceStepDO::getId)
                .last("LIMIT " + size));
    }

    /**
     * 获取 Redis 键前缀（便于后续扩展轨迹缓存）。
     *
     * @return 键前缀
     */
    public String cachePrefix() {
        return properties.getRedisPrefix() + "trace:";
    }
}
