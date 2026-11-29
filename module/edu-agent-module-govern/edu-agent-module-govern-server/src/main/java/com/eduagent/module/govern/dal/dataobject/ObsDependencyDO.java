package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 依赖关系数据对象，对应表 {@code edu_obs_dependency}。
 *
 * <p>保存 SkyWalking OAP 拓扑中的真实调用关系（服务→服务、服务→数据库/缓存），
 * 调用次数、延迟、错误率均取自 OAP 拓扑与链路指标。</p>
 */
@TableName("edu_obs_dependency")
public class ObsDependencyDO extends BaseDO {

    /** 主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 上游名称（服务名或基础设施名）。 */
    private String sourceName;

    /** 下游名称。 */
    private String targetName;

    /** 上游类型（服务 / 数据库 / 缓存 / 用户）。 */
    private String sourceType;

    /** 下游类型。 */
    private String targetType;

    /** 窗口内调用次数。 */
    private Long calls;

    /** 平均延迟（毫秒）。 */
    private Long latency;

    /** 错误率（百分比 0~100）。 */
    private Double errorRate;

    /** 统计窗口开始时间。 */
    private String windowStart;

    /** 统计窗口结束时间。 */
    private String windowEnd;

    /** 采集时间。 */
    private String collectedAt;

    /** 获取主键。 @return 主键 */
    public String getId() { return id; }

    /** 设置主键。 @param id 主键 */
    public void setId(String id) { this.id = id; }

    /** 获取上游名称。 @return 上游名称 */
    public String getSourceName() { return sourceName; }

    /** 设置上游名称。 @param sourceName 上游名称 */
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    /** 获取下游名称。 @return 下游名称 */
    public String getTargetName() { return targetName; }

    /** 设置下游名称。 @param targetName 下游名称 */
    public void setTargetName(String targetName) { this.targetName = targetName; }

    /** 获取上游类型。 @return 上游类型 */
    public String getSourceType() { return sourceType; }

    /** 设置上游类型。 @param sourceType 上游类型 */
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    /** 获取下游类型。 @return 下游类型 */
    public String getTargetType() { return targetType; }

    /** 设置下游类型。 @param targetType 下游类型 */
    public void setTargetType(String targetType) { this.targetType = targetType; }

    /** 获取调用次数。 @return 调用次数 */
    public Long getCalls() { return calls; }

    /** 设置调用次数。 @param calls 调用次数 */
    public void setCalls(Long calls) { this.calls = calls; }

    /** 获取延迟。 @return 延迟 */
    public Long getLatency() { return latency; }

    /** 设置延迟。 @param latency 延迟 */
    public void setLatency(Long latency) { this.latency = latency; }

    /** 获取错误率。 @return 错误率 */
    public Double getErrorRate() { return errorRate; }

    /** 设置错误率。 @param errorRate 错误率 */
    public void setErrorRate(Double errorRate) { this.errorRate = errorRate; }

    /** 获取窗口开始时间。 @return 窗口开始时间 */
    public String getWindowStart() { return windowStart; }

    /** 设置窗口开始时间。 @param windowStart 窗口开始时间 */
    public void setWindowStart(String windowStart) { this.windowStart = windowStart; }

    /** 获取窗口结束时间。 @return 窗口结束时间 */
    public String getWindowEnd() { return windowEnd; }

    /** 设置窗口结束时间。 @param windowEnd 窗口结束时间 */
    public void setWindowEnd(String windowEnd) { this.windowEnd = windowEnd; }

    /** 获取采集时间。 @return 采集时间 */
    public String getCollectedAt() { return collectedAt; }

    /** 设置采集时间。 @param collectedAt 采集时间 */
    public void setCollectedAt(String collectedAt) { this.collectedAt = collectedAt; }
}
