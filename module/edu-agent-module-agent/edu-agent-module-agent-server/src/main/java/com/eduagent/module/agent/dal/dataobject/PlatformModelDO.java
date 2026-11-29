package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 平台模型数据对象，对应表 {@code platform_model}。
 *
 * <p>承载上下文窗口、价格、权重与健康状态等模型元信息，供 Agent 详情与模型目录查询。</p>
 */
@TableName("platform_model")
public class PlatformModelDO extends BaseDO {

    /** 模型 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 模型名称。 */
    private String name;

    /** 厂商。 */
    private String vendor;

    /** 类型：chat / embedding / rerank。 */
    private String type;

    /** 部署方式。 */
    private String deployment;

    /** 上下文窗口。 */
    private Integer contextWindow;

    /** 输入单价（元/千 Token）。 */
    private Double inputPrice;

    /** 输出单价（元/千 Token）。 */
    private Double outputPrice;

    /** 是否启用。 */
    private Boolean enabled;

    /** 流量权重。 */
    private Integer weight;

    /** P95 延迟（毫秒）。 */
    private Long latencyP95;

    /** QPS。 */
    private Integer qps;

    /** 错误率（百分比）。 */
    private Double errorRate;

    /** 今日调用量。 */
    private Integer todayCalls;

    /** 今日 Token 数。 */
    private Long todayTokens;

    /** 健康状态。 */
    private String status;

    /** 供应商 ID。 */
    private String providerId;

    /** 备注。 */
    private String note;

    /** 获取模型 ID。 @return 模型 ID */
    public String getId() { return id; }

    /** 设置模型 ID。 @param id 模型 ID */
    public void setId(String id) { this.id = id; }

    /** 获取模型名称。 @return 模型名称 */
    public String getName() { return name; }

    /** 设置模型名称。 @param name 模型名称 */
    public void setName(String name) { this.name = name; }

    /** 获取厂商。 @return 厂商 */
    public String getVendor() { return vendor; }

    /** 设置厂商。 @param vendor 厂商 */
    public void setVendor(String vendor) { this.vendor = vendor; }

    /** 获取类型。 @return 类型 */
    public String getType() { return type; }

    /** 设置类型。 @param type 类型 */
    public void setType(String type) { this.type = type; }

    /** 获取部署方式。 @return 部署方式 */
    public String getDeployment() { return deployment; }

    /** 设置部署方式。 @param deployment 部署方式 */
    public void setDeployment(String deployment) { this.deployment = deployment; }

    /** 获取上下文窗口。 @return 上下文窗口 */
    public Integer getContextWindow() { return contextWindow; }

    /** 设置上下文窗口。 @param contextWindow 上下文窗口 */
    public void setContextWindow(Integer contextWindow) { this.contextWindow = contextWindow; }

    /** 获取输入单价。 @return 输入单价 */
    public Double getInputPrice() { return inputPrice; }

    /** 设置输入单价。 @param inputPrice 输入单价 */
    public void setInputPrice(Double inputPrice) { this.inputPrice = inputPrice; }

    /** 获取输出单价。 @return 输出单价 */
    public Double getOutputPrice() { return outputPrice; }

    /** 设置输出单价。 @param outputPrice 输出单价 */
    public void setOutputPrice(Double outputPrice) { this.outputPrice = outputPrice; }

    /** 获取是否启用。 @return 是否启用 */
    public Boolean getEnabled() { return enabled; }

    /** 设置是否启用。 @param enabled 是否启用 */
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    /** 获取流量权重。 @return 流量权重 */
    public Integer getWeight() { return weight; }

    /** 设置流量权重。 @param weight 流量权重 */
    public void setWeight(Integer weight) { this.weight = weight; }

    /** 获取 P95 延迟。 @return P95 延迟（毫秒） */
    public Long getLatencyP95() { return latencyP95; }

    /** 设置 P95 延迟。 @param latencyP95 P95 延迟（毫秒） */
    public void setLatencyP95(Long latencyP95) { this.latencyP95 = latencyP95; }

    /** 获取 QPS。 @return QPS */
    public Integer getQps() { return qps; }

    /** 设置 QPS。 @param qps QPS */
    public void setQps(Integer qps) { this.qps = qps; }

    /** 获取错误率。 @return 错误率 */
    public Double getErrorRate() { return errorRate; }

    /** 设置错误率。 @param errorRate 错误率 */
    public void setErrorRate(Double errorRate) { this.errorRate = errorRate; }

    /** 获取今日调用量。 @return 今日调用量 */
    public Integer getTodayCalls() { return todayCalls; }

    /** 设置今日调用量。 @param todayCalls 今日调用量 */
    public void setTodayCalls(Integer todayCalls) { this.todayCalls = todayCalls; }

    /** 获取今日 Token 数。 @return 今日 Token 数 */
    public Long getTodayTokens() { return todayTokens; }

    /** 设置今日 Token 数。 @param todayTokens 今日 Token 数 */
    public void setTodayTokens(Long todayTokens) { this.todayTokens = todayTokens; }

    /** 获取健康状态。 @return 健康状态 */
    public String getStatus() { return status; }

    /** 设置健康状态。 @param status 健康状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取供应商 ID。 @return 供应商 ID */
    public String getProviderId() { return providerId; }

    /** 设置供应商 ID。 @param providerId 供应商 ID */
    public void setProviderId(String providerId) { this.providerId = providerId; }

    /** 获取备注。 @return 备注 */
    public String getNote() { return note; }

    /** 设置备注。 @param note 备注 */
    public void setNote(String note) { this.note = note; }
}
