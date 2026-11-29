package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 批改请求 VO。
 *
 * <p>paperId 为空或不存在时，按 knowledge / count / duration / difficulty 现场组卷后批改。</p>
 *
 * @param paperId    试卷 ID
 * @param knowledge  知识点列表（组卷回退参数）
 * @param count      题量（组卷回退参数）
 * @param duration   时长（组卷回退参数）
 * @param difficulty 难度取向（组卷回退参数）
 */
public record AssessmentGradeReqVO(String paperId, List<String> knowledge, Integer count,
                                   Integer duration, String difficulty) {
}
