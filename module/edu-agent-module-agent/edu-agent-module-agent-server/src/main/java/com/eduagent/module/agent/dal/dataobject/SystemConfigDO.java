package com.eduagent.module.agent.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 系统配置数据对象，对应表 {@code system_config}。
 *
 * <p>承载设置页配置中心的运行参数；{@code key}、{@code value} 为数据库关键字，
 * 通过反引号显式引用，保证 MySQL 与 H2（MODE=MySQL）均可正常读写。</p>
 */
@TableName("system_config")
public class SystemConfigDO extends BaseDO {

    /** 配置 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 配置键，如 ratelimit.global.qps。 */
    @TableField("`key`")
    private String configKey;

    /** 配置说明。 */
    private String description;

    /** 值类型：string / number / boolean / enum。 */
    private String type;

    /** 配置值。 */
    @TableField("`value`")
    private String configValue;

    /** 生效环境：prod / all 等。 */
    private String env;

    /** 更新时间（展示用，yyyy-MM-dd HH:mm）。 */
    private String updatedAt;

    /** 获取配置 ID。 @return 配置 ID */
    public String getId() { return id; }

    /** 设置配置 ID。 @param id 配置 ID */
    public void setId(String id) { this.id = id; }

    /** 获取配置键。 @return 配置键 */
    public String getConfigKey() { return configKey; }

    /** 设置配置键。 @param configKey 配置键 */
    public void setConfigKey(String configKey) { this.configKey = configKey; }

    /** 获取配置说明。 @return 配置说明 */
    public String getDescription() { return description; }

    /** 设置配置说明。 @param description 配置说明 */
    public void setDescription(String description) { this.description = description; }

    /** 获取值类型。 @return 值类型 */
    public String getType() { return type; }

    /** 设置值类型。 @param type 值类型 */
    public void setType(String type) { this.type = type; }

    /** 获取配置值。 @return 配置值 */
    public String getConfigValue() { return configValue; }

    /** 设置配置值。 @param configValue 配置值 */
    public void setConfigValue(String configValue) { this.configValue = configValue; }

    /** 获取生效环境。 @return 生效环境 */
    public String getEnv() { return env; }

    /** 设置生效环境。 @param env 生效环境 */
    public void setEnv(String env) { this.env = env; }

    /** 获取更新时间。 @return 更新时间（展示用） */
    public String getUpdatedAt() { return updatedAt; }

    /** 设置更新时间。 @param updatedAt 更新时间（展示用） */
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
