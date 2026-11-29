package com.eduagent.module.agent.controller.admin.vo;

/**
 * 处理记忆冲突请求 VO。
 *
 * @param action 处置动作，keep 表示保留，其余值视为归档
 */
public record MemoryResolveReqVO(String action) {
}
