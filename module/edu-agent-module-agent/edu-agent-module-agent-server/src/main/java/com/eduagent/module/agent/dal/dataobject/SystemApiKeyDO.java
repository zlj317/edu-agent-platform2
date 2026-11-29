package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 开放 API Key 数据对象，对应表 {@code system_api_key}。
 *
 * <p>供教务系统、仿真平台等外部应用按 scope 最小授权调用；
 * 授权范围以 JSON 数组字符串落库，避免引入额外关联表。</p>
 */
@TableName("system_api_key")
public class SystemApiKeyDO extends BaseDO {

    /** 密钥 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 应用名称。 */
    private String name;

    /** 密钥前缀，形如 sk-xxxxxxxx。 */
    private String prefix;

    /** 授权范围 JSON 数组。 */
    private String scopesJson;

    /** 近 30 天调用量。 */
    private Long calls30d;

    /** 最近使用时间（展示用）。 */
    private String lastUsedAt;

    /** 状态：启用 / 停用 / 测试。 */
    private String status;

    /** 获取密钥 ID。 @return 密钥 ID */
    public String getId() { return id; }

    /** 设置密钥 ID。 @param id 密钥 ID */
    public void setId(String id) { this.id = id; }

    /** 获取应用名称。 @return 应用名称 */
    public String getName() { return name; }

    /** 设置应用名称。 @param name 应用名称 */
    public void setName(String name) { this.name = name; }

    /** 获取密钥前缀。 @return 密钥前缀 */
    public String getPrefix() { return prefix; }

    /** 设置密钥前缀。 @param prefix 密钥前缀 */
    public void setPrefix(String prefix) { this.prefix = prefix; }

    /** 获取授权范围 JSON。 @return 授权范围 JSON */
    public String getScopesJson() { return scopesJson; }

    /** 设置授权范围 JSON。 @param scopesJson 授权范围 JSON */
    public void setScopesJson(String scopesJson) { this.scopesJson = scopesJson; }

    /** 获取近 30 天调用量。 @return 调用量 */
    public Long getCalls30d() { return calls30d; }

    /** 设置近 30 天调用量。 @param calls30d 调用量 */
    public void setCalls30d(Long calls30d) { this.calls30d = calls30d; }

    /** 获取最近使用时间。 @return 最近使用时间（展示用） */
    public String getLastUsedAt() { return lastUsedAt; }

    /** 设置最近使用时间。 @param lastUsedAt 最近使用时间（展示用） */
    public void setLastUsedAt(String lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }
}
