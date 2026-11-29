package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 慢查询记录数据对象，对应表 {@code edu_obs_slow_query}。
 *
 * <p>保存 SkyWalking OAP {@code getTopNRecords / top_n_database_statement} 采样的真实慢语句，
 * OAP 未开启慢语句采样时不写入任何记录。</p>
 */
@TableName("edu_obs_slow_query")
public class ObsSlowQueryDO extends BaseDO {

    /** 主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 服务名。 */
    private String serviceName;

    /** 慢语句文本（已按长度截断）。 */
    private String statement;

    /** 耗时（毫秒）。 */
    private Long latency;

    /** 关联链路 ID。 */
    private String traceId;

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

    /** 获取慢语句。 @return 慢语句 */
    public String getStatement() { return statement; }

    /** 设置慢语句。 @param statement 慢语句 */
    public void setStatement(String statement) { this.statement = statement; }

    /** 获取耗时。 @return 耗时 */
    public Long getLatency() { return latency; }

    /** 设置耗时。 @param latency 耗时 */
    public void setLatency(Long latency) { this.latency = latency; }

    /** 获取链路 ID。 @return 链路 ID */
    public String getTraceId() { return traceId; }

    /** 设置链路 ID。 @param traceId 链路 ID */
    public void setTraceId(String traceId) { this.traceId = traceId; }

    /** 获取采集时间。 @return 采集时间 */
    public String getCollectedAt() { return collectedAt; }

    /** 设置采集时间。 @param collectedAt 采集时间 */
    public void setCollectedAt(String collectedAt) { this.collectedAt = collectedAt; }
}
