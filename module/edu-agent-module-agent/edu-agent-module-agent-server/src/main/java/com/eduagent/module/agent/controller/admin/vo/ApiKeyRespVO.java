package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 开放 API Key 视图 VO，字段与设置页开放密钥列表一致。
 *
 * @param id         密钥 ID
 * @param name       应用名称
 * @param prefix     密钥前缀（sk-xxxxxxxx）
 * @param scopes     授权范围
 * @param calls30d   近 30 天调用量
 * @param lastUsedAt 最近使用时间
 * @param createdAt  创建时间
 * @param status     状态
 */
public record ApiKeyRespVO(String id, String name, String prefix, List<String> scopes,
                           Long calls30d, String lastUsedAt, String createdAt, String status) {
}
