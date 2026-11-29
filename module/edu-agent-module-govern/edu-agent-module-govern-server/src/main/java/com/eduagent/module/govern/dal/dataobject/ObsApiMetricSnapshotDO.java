package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * API 指标快照数据对象，对应表 {@code edu_obs_api_metric_snapshot}。
 *
 * <p>保存 SkyWalking OAP 端点级真实指标（RPM / 平均耗时 / 成功率 / 错误率），
 * 用于 API 列表页的历史回溯与趋势对比。</p>
 */
@TableName("edu_obs_api_metric_snapshot")
public class ObsApiMetricSnapshotDO extends BaseDO {

    /** 主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 服务名。 */
    private String serviceName;

    /** 端点 ID。 */
    private String endpointId;

    /** 端点名。 */
    private String endpointName;

    /** 每分钟请求数（RPM）。 */
    private Double rpm;

    /** 平均响应时间（毫秒）。 */
    private Double respTime;

    /** 成功率（百分比 0~100）。 */
    private Double sla;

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

    /** 获取端点 ID。 @return 端点 ID */
    public String getEndpointId() { return endpointId; }

    /** 设置端点 ID。 @param endpointId 端点 ID */
    public void setEndpointId(String endpointId) { this.endpointId = endpointId; }

    /** 获取端点名。 @return 端点名 */
    public String getEndpointName() { return endpointName; }

    /** 设置端点名。 @param endpointName 端点名 */
    public void setEndpointName(String endpointName) { this.endpointName = endpointName; }

    /** 获取 RPM。 @return RPM */
    public Double getRpm() { return rpm; }

    /** 设置 RPM。 @param rpm RPM */
    public void setRpm(Double rpm) { this.rpm = rpm; }

    /** 获取平均响应时间。 @return 平均响应时间 */
    public Double getRespTime() { return respTime; }

    /** 设置平均响应时间。 @param respTime 平均响应时间 */
    public void setRespTime(Double respTime) { this.respTime = respTime; }

    /** 获取成功率。 @return 成功率 */
    public Double getSla() { return sla; }

    /** 设置成功率。 @param sla 成功率 */
    public void setSla(Double sla) { this.sla = sla; }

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
