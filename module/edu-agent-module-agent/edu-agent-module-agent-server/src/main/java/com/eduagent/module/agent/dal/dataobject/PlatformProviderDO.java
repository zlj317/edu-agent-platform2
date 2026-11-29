package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 平台供应商数据对象，对应表 {@code platform_provider}。
 *
 * <p>承载推理集群 / 公有云的端点、区域、健康状态与流量权重，models 以逗号分隔落库。</p>
 */
@TableName("platform_provider")
public class PlatformProviderDO extends BaseDO {

    /** 供应商 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 供应商名称。 */
    private String name;

    /** 接入类型。 */
    private String type;

    /** 服务端点。 */
    private String endpoint;

    /** 区域。 */
    private String region;

    /** 健康状态。 */
    private String status;

    /** P95 延迟（毫秒）。 */
    private Long latencyP95;

    /** 错误率（百分比）。 */
    private Double errorRate;

    /** QPS。 */
    private Integer qps;

    /** 承载模型 ID 列表，英文逗号分隔。 */
    private String models;

    /** 流量权重。 */
    private Integer weight;

    /** 获取供应商 ID。 @return 供应商 ID */
    public String getId() { return id; }

    /** 设置供应商 ID。 @param id 供应商 ID */
    public void setId(String id) { this.id = id; }

    /** 获取供应商名称。 @return 供应商名称 */
    public String getName() { return name; }

    /** 设置供应商名称。 @param name 供应商名称 */
    public void setName(String name) { this.name = name; }

    /** 获取接入类型。 @return 接入类型 */
    public String getType() { return type; }

    /** 设置接入类型。 @param type 接入类型 */
    public void setType(String type) { this.type = type; }

    /** 获取服务端点。 @return 服务端点 */
    public String getEndpoint() { return endpoint; }

    /** 设置服务端点。 @param endpoint 服务端点 */
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }

    /** 获取区域。 @return 区域 */
    public String getRegion() { return region; }

    /** 设置区域。 @param region 区域 */
    public void setRegion(String region) { this.region = region; }

    /** 获取健康状态。 @return 健康状态 */
    public String getStatus() { return status; }

    /** 设置健康状态。 @param status 健康状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取 P95 延迟。 @return P95 延迟（毫秒） */
    public Long getLatencyP95() { return latencyP95; }

    /** 设置 P95 延迟。 @param latencyP95 P95 延迟（毫秒） */
    public void setLatencyP95(Long latencyP95) { this.latencyP95 = latencyP95; }

    /** 获取错误率。 @return 错误率 */
    public Double getErrorRate() { return errorRate; }

    /** 设置错误率。 @param errorRate 错误率 */
    public void setErrorRate(Double errorRate) { this.errorRate = errorRate; }

    /** 获取 QPS。 @return QPS */
    public Integer getQps() { return qps; }

    /** 设置 QPS。 @param qps QPS */
    public void setQps(Integer qps) { this.qps = qps; }

    /** 获取模型串。 @return 模型串 */
    public String getModels() { return models; }

    /** 设置模型串。 @param models 模型串 */
    public void setModels(String models) { this.models = models; }

    /** 获取流量权重。 @return 流量权重 */
    public Integer getWeight() { return weight; }

    /** 设置流量权重。 @param weight 流量权重 */
    public void setWeight(Integer weight) { this.weight = weight; }
}
