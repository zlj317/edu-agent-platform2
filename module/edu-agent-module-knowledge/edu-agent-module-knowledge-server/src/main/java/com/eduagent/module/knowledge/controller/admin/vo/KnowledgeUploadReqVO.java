package com.eduagent.module.knowledge.controller.admin.vo;

/**
 * 文档上传请求 VO。
 *
 * <p>字段与旧版自由格式请求体保持一致：kbId / name / type / content，
 * 缺省值由 Service 统一补齐，避免不同入口行为不一致。</p>
 *
 * @param kbId    目标知识库 ID
 * @param name    文档名称
 * @param type    文件类型
 * @param content 文档正文
 */
public record KnowledgeUploadReqVO(String kbId, String name, String type, String content) {
}
