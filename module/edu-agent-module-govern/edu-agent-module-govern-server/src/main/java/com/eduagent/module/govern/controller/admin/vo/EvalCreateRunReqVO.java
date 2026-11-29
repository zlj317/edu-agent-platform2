package com.eduagent.module.govern.controller.admin.vo;

/**
 * 发起评测请求 VO。
 *
 * @param datasetId     数据集 ID
 * @param model         模型 ID
 * @param promptVersion Prompt 版本
 * @param agent         Agent 名称（兼容旧字段）
 * @param agentName     Agent 名称（前端表单字段）
 * @param name          运行名称
 */
public record EvalCreateRunReqVO(String datasetId, String model, String promptVersion,
                                 String agent, String agentName, String name) {
}
