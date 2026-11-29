package com.eduagent.framework.mybatis;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 数据对象基类：统一承载审计字段与逻辑删除标记。
 *
 * <p>所有 DO 继承本类后，MyBatis-Plus 会自动完成 createTime / updateTime / creator / updater
 * 的填充（见 {@link DefaultMetaObjectHandler}），并在查询时自动过滤 deleted = 1 的记录。</p>
 */
public abstract class BaseDO implements Serializable {

    /** 创建时间，插入时自动填充。 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间，插入与更新时自动填充。 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 创建人，插入时自动填充（缺省为 system）。 */
    @TableField(fill = FieldFill.INSERT)
    private String creator;

    /** 更新人，插入与更新时自动填充（缺省为 system）。 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updater;

    /** 逻辑删除标记：0 未删除、1 已删除，由 MyBatis-Plus 自动处理。 */
    @TableLogic
    private Integer deleted;

    /**
     * 获取创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 设置创建时间。
     *
     * @param createTime 创建时间
     */
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /**
     * 获取更新时间。
     *
     * @return 更新时间
     */
    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    /**
     * 设置更新时间。
     *
     * @param updateTime 更新时间
     */
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    /**
     * 获取创建人。
     *
     * @return 创建人
     */
    public String getCreator() {
        return creator;
    }

    /**
     * 设置创建人。
     *
     * @param creator 创建人
     */
    public void setCreator(String creator) {
        this.creator = creator;
    }

    /**
     * 获取更新人。
     *
     * @return 更新人
     */
    public String getUpdater() {
        return updater;
    }

    /**
     * 设置更新人。
     *
     * @param updater 更新人
     */
    public void setUpdater(String updater) {
        this.updater = updater;
    }

    /**
     * 获取逻辑删除标记。
     *
     * @return 0 未删除、1 已删除
     */
    public Integer getDeleted() {
        return deleted;
    }

    /**
     * 设置逻辑删除标记。
     *
     * @param deleted 0 未删除、1 已删除
     */
    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }
}
