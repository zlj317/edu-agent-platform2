package com.eduagent.module.agent.controller.admin.vo;

import java.util.Map;

/**
 * 控制台直连调用工具请求 VO。
 *
 * @param args     调用参数
 * @param approved 是否已人工审批，为 null 时默认 false
 */
public record ToolInvokeReqVO(Map<String, Object> args, Boolean approved) {
}
