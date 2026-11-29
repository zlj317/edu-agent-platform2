package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 文档受控访问配置 VO。
 *
 * @param url             预览地址
 * @param expireAt        过期时间
 * @param watermark       水印文案
 * @param downloadAllowed 是否允许下载
 * @param printAllowed    是否允许打印
 */
public record KnowledgeDocAccessRespVO(String url, String expireAt, String watermark,
                                       Boolean downloadAllowed, Boolean printAllowed) {
}
