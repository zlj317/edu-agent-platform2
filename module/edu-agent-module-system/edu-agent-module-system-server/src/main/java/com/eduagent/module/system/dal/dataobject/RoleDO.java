package com.eduagent.module.system.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 角色数据对象，对应表 {@code system_role}。
 */
@TableName("system_role")
public class RoleDO extends BaseDO {

    /** 角色 ID，主键（如 R-ADMIN）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 角色编码（admin / operator / teacher / student）。 */
    private String code;

    /** 角色中文名称。 */
    private String name;

    /** 角色说明。 */
    private String description;

    /** 获取角色 ID。 @return 角色 ID */
    public String getId() { return id; }

    /** 设置角色 ID。 @param id 角色 ID */
    public void setId(String id) { this.id = id; }

    /** 获取角色编码。 @return 角色编码 */
    public String getCode() { return code; }

    /** 设置角色编码。 @param code 角色编码 */
    public void setCode(String code) { this.code = code; }

    /** 获取角色中文名称。 @return 角色中文名称 */
    public String getName() { return name; }

    /** 设置角色中文名称。 @param name 角色中文名称 */
    public void setName(String name) { this.name = name; }

    /** 获取角色说明。 @return 角色说明 */
    public String getDescription() { return description; }

    /** 设置角色说明。 @param description 角色说明 */
    public void setDescription(String description) { this.description = description; }
}
