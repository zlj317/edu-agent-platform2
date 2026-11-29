package com.eduagent.module.agent.controller.admin.vo;

/**
 * Agent 运营统计 VO，字段与旧版 stats JSON 完全一致。
 *
 * @param total          Agent 总数
 * @param published      已发布数量
 * @param gray           灰度中数量
 * @param draft          草稿数量
 * @param sessionsToday  今日会话量
 * @param satisfaction   平均满意度
 */
public record AgentStatsRespVO(Integer total, Long published, Long gray, Long draft,
                               Long sessionsToday, Double satisfaction) {
}
