package com.eduagent.spi.core;

import com.eduagent.spi.model.GuardrailVerdict;

/**
 * 双向护栏：输入注入检测与脱敏、输出合规校验（FR-42/43）。
 *
 * <p>使用场景：用户输入进入模型前做注入/PII 检测与脱敏；模型输出返回用户前做合规校验与掩码。
 * 输入侧未通过时由调用方直接拒绝，不再进入后续链路。</p>
 */
public interface Guardrail {

    /**
     * 校验并脱敏用户输入。
     *
     * @param text 原始用户输入
     * @return 判定结果，含是否放行、风险等级与脱敏后的文本
     */
    GuardrailVerdict checkInput(String text);

    /**
     * 对模型输出做合规掩码。
     *
     * @param text 模型输出文本
     * @return 掩码后的安全文本
     */
    String maskOutput(String text);
}
