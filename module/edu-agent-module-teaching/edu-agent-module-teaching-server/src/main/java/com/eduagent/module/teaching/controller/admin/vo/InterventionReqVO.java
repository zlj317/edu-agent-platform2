package com.eduagent.module.teaching.controller.admin.vo;

/**
 * 教学干预请求 VO。
 *
 * @param target 目标班级
 * @param focus  聚焦知识点
 */
public record InterventionReqVO(String target, String focus) {
}
