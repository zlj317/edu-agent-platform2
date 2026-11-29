package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 服务指标快照数据对象，对应表 {@code edu_obs_service_metric_snapshot}。
 *
 * <p>每次打开服务详情时，把 SkyWalking OAP 返回的真实 RPM / SLA / APDEX / 平均耗时 / P95 / P99
 * 落库，形成可按时间回溯的指标快照。OAP 无数据时不写入，避免产生虚假记录。</p>
 */
@TableName("edu_obs_service_metric_snapshot")
public class ObsServiceMetricSnapshotDO extends BaseDO {

    /** 主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 服务名。 */
    private String serviceName;

    /** 每分钟请求数（RPM）。 */
    private Double rpm;

    /** 成功率（百分比 0~100）。 */
    private Double sla;

    /** APDEX 评分（0~100）。 */
    private Double apdex;

    /** 平均响应时间（毫秒）。 */
    private Double avgRespTime;

    /** P95 响应时间（毫秒）。 */
    private Double p95;

    /** P99 响应时间（毫秒）。 */
    private Double p99;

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

    /** 获取服务名。 @return 服务名 */
    public String getServiceName() { return serviceName; }

    /** 设置服务名。 @param serviceName 服务名 */
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }

    /** 获取 RPM。 @return RPM */
    public Double getRpm() { return rpm; }

    /** 设置 RPM。 @param rpm RPM */
    public void setRpm(Double rpm) { this.rpm = rpm; }

    /** 获取成功率。 @return 成功率 */
    public Double getSla() { return sla; }

    /** 设置成功率。 @param sla 成功率 */
    public void setSla(Double sla) { this.sla = sla; }

    /** 获取 APDEX。 @return APDEX */
    public Double getApdex() { return apdex; }

    /** 设置 APDEX。 @param apdex APDEX */
    public void setApdex(Double apdex) { this.apdex = apdex; }

    /** 获取平均响应时间。 @return 平均响应时间 */
    public Double getAvgRespTime() { return avgRespTime; }

    /** 设置平均响应时间。 @param avgRespTime 平均响应时间 */
    public void setAvgRespTime(Double avgRespTime) { this.avgRespTime = avgRespTime; }

    /** 获取 P95。 @return P95 */
    public Double getP95() { return p95; }

    /** 设置 P95。 @param p95 P95 */
    public void setP95(Double p95) { this.p95 = p95; }

    /** 获取 P99。 @return P99 */
    public Double getP99() { return p99; }

    /** 设置 P99。 @param p99 P99 */
    public void setP99(Double p99) { this.p99 = p99; }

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
