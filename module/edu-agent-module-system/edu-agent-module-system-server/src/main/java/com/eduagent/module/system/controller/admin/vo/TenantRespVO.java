package com.eduagent.module.system.controller.admin.vo;

import java.util.List;

/**
 * 租户视图 VO。
 *
 * <p>字段与旧版租户列表 JSON 一致，并在末尾补充 usedPercent、userCount、agentCount。</p>
 *
 * @param id            租户 ID
 * @param name          租户全称
 * @param shortName     租户简称
 * @param plan          套餐
 * @param orgs          组织列表
 * @param students      学生人数
 * @param teachers      教师人数
 * @param tokenQuota    Token 配额
 * @param tokenUsed     已用 Token
 * @param monthlyBudget 月度预算
 * @param monthlyCost   月度成本
 * @param status        租户状态
 * @param expireAt      到期日期
 * @param contact       联系方式
 * @param createdAt     创建日期
 * @param usedPercent   用量百分比（保留一位小数）
 * @param userCount     租户下用户数
 * @param agentCount    Agent 数量（平台共享）
 */
public record TenantRespVO(String id, String name, String shortName, String plan, List<String> orgs,
                           Integer students, Integer teachers, Long tokenQuota, Long tokenUsed,
                           Long monthlyBudget, Long monthlyCost, String status, String expireAt,
                           String contact, String createdAt, Double usedPercent, Long userCount,
                           Integer agentCount) {
}
