package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * API 目录数据对象，对应表 {@code edu_obs_api_catalog}。
 *
 * <p>记录 SkyWalking OAP 中真实存在的服务端点（服务名 + 端点名 + 端点 ID），
 * 每次查询服务 API 列表时做幂等 upsert，最近上报时间取 OAP 查询时刻。</p>
 */
@TableName("edu_obs_api_catalog")
public class ObsApiCatalogDO extends BaseDO {

    /** 主键：服务名 + 端点 ID 的稳定摘要。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属服务名（OAP serviceName）。 */
    private String serviceName;

    /** 端点 ID（OAP endpointId，Base64 编码）。 */
    private String endpointId;

    /** 端点名称，如 GET:/api/v1/auth/me。 */
    private String endpointName;

    /** 最近一次从 OAP 观测到的时间（yyyy-MM-dd HH:mm:ss）。 */
    private String lastSeenAt;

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

    /** 获取最近观测时间。 @return 最近观测时间 */
    public String getLastSeenAt() { return lastSeenAt; }

    /** 设置最近观测时间。 @param lastSeenAt 最近观测时间 */
    public void setLastSeenAt(String lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
