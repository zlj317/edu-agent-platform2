package com.eduagent.module.agent.controller.admin.vo;

/**
 * Prompt 版本视图 VO，字段与旧版版本条目 JSON 完全一致。
 *
 * @param version   版本号
 * @param status    状态
 * @param author    作者
 * @param createdAt 创建时间
 * @param note      变更说明
 * @param evalScore 评测得分
 * @param content   提示词正文
 * @param tokens    平均 Token 数
 */
public record PromptVersionRespVO(String version, String status, String author, String createdAt,
                                  String note, Double evalScore, String content, Integer tokens) {
}
