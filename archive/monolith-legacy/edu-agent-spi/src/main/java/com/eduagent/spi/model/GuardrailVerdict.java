package com.eduagent.spi.model;

/**
 * 护栏判定结果。sanitized 为脱敏后的文本，riskLevel ∈ {none, low, medium, high}。
 *
 * @param allowed   是否允许继续（false 表示应直接拒绝）
 * @param reason    判定原因（allowed=true 时通常为 null）
 * @param riskLevel 风险等级：none/low/medium/high
 * @param sanitized 脱敏（掩码）后的文本，供后续链路安全使用
 */
public record GuardrailVerdict(
        boolean allowed,
        String reason,
        String riskLevel,
        String sanitized
) {
    /**
     * 构造「通过」判定。
     *
     * @param text 原始文本（无风险，直接透传）
     * @return 通过且风险等级为 none 的判定结果
     */
    public static GuardrailVerdict pass(String text) {
        // 无风险：放行原文本，风险等级 none，无需原因
        return new GuardrailVerdict(true, null, "none", text);
    }
}
