package com.eduagent.module.teaching.controller.admin.vo;

import java.util.List;

/**
 * 实训评测请求 VO。
 *
 * @param rounds     对话轮次（元素结构不参与评分，仅取数量）
 * @param scenarioId 场景 ID
 */
public record TrainingEvaluateReqVO(List<Object> rounds, String scenarioId) {
}
