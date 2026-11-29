package com.eduagent.framework.mybatis;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 审计字段自动填充处理器。
 *
 * <p>插入时填充 createTime、updateTime、creator、updater；更新时刷新 updateTime 与 updater。
 * 字段为空时才填充，允许调用方显式指定（例如数据迁移场景）。</p>
 */
@Component
public class DefaultMetaObjectHandler implements MetaObjectHandler {

    /** 默认操作人，未接入登录上下文时使用。 */
    private static final String DEFAULT_OPERATOR = "system";

    /**
     * 插入时自动填充审计字段。
     *
     * @param metaObject 目标对象元信息
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        // strictInsertFill 仅在字段为 null 时写入，避免覆盖业务显式赋值
        strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "creator", String.class, DEFAULT_OPERATOR);
        strictInsertFill(metaObject, "updater", String.class, DEFAULT_OPERATOR);
    }

    /**
     * 更新时自动填充审计字段。
     *
     * @param metaObject 目标对象元信息
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        // 更新时间始终刷新为当前时间，更新人仅在为空时补默认值
        strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        strictUpdateFill(metaObject, "updater", String.class, DEFAULT_OPERATOR);
    }
}
