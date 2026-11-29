package com.eduagent.module.chat.api;

import java.util.List;

/**
 * 链路概览 DTO。
 *
 * @param traceId        链路 ID
 * @param conversationId 会话 ID
 * @param startedAt      开始时间
 * @param entry          入口步骤
 * @param durationMs     总耗时（毫秒）
 * @param status         链路状态：OK / ERROR
 * @param types          涉及步骤类型
 * @param steps          步骤明细
 */
public record TraceDTO(String traceId, String conversationId, String startedAt, String entry,
                       Long durationMs, String status, List<String> types, List<TraceStepDTO> steps) {

    /**
     * 链路步骤 DTO。
     *
     * @param name       步骤名称
     * @param durationMs 步骤耗时（毫秒）
     * @param status     步骤状态
     */
    public record TraceStepDTO(String name, Long durationMs, String status) {
    }
}
