package com.eduagent.module.agent.controller.admin.vo;

/**
 * 系统配置视图 VO，字段与设置页配置中心一致。
 *
 * @param key         配置键
 * @param description 配置说明
 * @param type        值类型：string / number / boolean / enum
 * @param value       配置值
 * @param env         生效环境
 * @param updatedAt   更新时间（yyyy-MM-dd HH:mm）
 */
public record SystemConfigRespVO(String key, String description, String type, String value,
                                 String env, String updatedAt) {
}
