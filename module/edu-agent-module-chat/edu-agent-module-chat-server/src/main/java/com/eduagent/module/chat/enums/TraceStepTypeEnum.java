package com.eduagent.module.chat.enums;

/**
 * 链路步骤类型枚举。
 *
 * <p>类型值写入 trace_step.type，供可观测页面按阶段着色与聚合；
 * 原生步骤与旧版保持一致，新增 MODEL 用于记录模型调用耗时与失败状态。</p>
 */
public enum TraceStepTypeEnum {

    /** 输入护栏。 */
    GUARDRAIL("GUARDRAIL"),

    /** 意图识别与规划。 */
    PLAN("PLAN"),

    /** 知识检索。 */
    RETRIEVAL("RETRIEVAL"),

    /** MCP 工具调用。 */
    TOOL("TOOL"),

    /** 模型路由。 */
    ROUTE("ROUTE"),

    /** 模型生成。 */
    MODEL("MODEL"),

    /** 引用校验。 */
    CITATION("CITATION"),

    /** 用量计量。 */
    USAGE("USAGE");

    /** 类型值。 */
    private final String value;

    /**
     * 构造函数。
     *
     * @param value 类型值
     */
    TraceStepTypeEnum(String value) {
        this.value = value;
    }

    /**
     * 获取类型值。
     *
     * @return 类型值
     */
    public String getValue() {
        return value;
    }
}
