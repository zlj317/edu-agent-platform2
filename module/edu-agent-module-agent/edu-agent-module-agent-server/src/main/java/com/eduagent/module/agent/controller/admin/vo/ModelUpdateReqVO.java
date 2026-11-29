package com.eduagent.module.agent.controller.admin.vo;

/**
 * 更新模型权重 / 启用状态请求 VO。
 *
 * <p>字段为 null 表示不修改；两个字段可单独提交，也可同时提交。</p>
 *
 * @param weight  流量权重（0-100），为 null 时保持不变
 * @param enabled 是否启用，为 null 时保持不变
 */
public record ModelUpdateReqVO(Integer weight, Boolean enabled) {
}
