package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 试卷生成请求 VO。
 *
 * @param knowledge  知识点列表
 * @param count      题量
 * @param duration   时长
 * @param difficulty 难度取向
 */
public record AssessmentPaperReqVO(List<String> knowledge, Integer count, Integer duration, String difficulty) {
}
