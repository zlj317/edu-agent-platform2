package com.eduagent.spi.core;

import java.util.stream.Stream;

/**
 * 模型抽象（FR-09）：公有云与私有化模型统一接口，业务代码不感知厂商 SDK。
 *
 * <p>使用场景：上层按统一接口选择厂商与模型 ID 进行流式生成，实现供应商可替换。</p>
 */
public interface ChatModel {

    /**
     * 模型唯一标识。
     *
     * @return 模型 ID
     */
    String id();

    /**
     * 厂商名称。
     *
     * @return 厂商标识
     */
    String vendor();

    /**
     * 面向用户展示的模型名称。
     *
     * @return 展示名
     */
    String displayName();

    /**
     * 流式生成：逐 Token 返回。
     *
     * @param prompt  提示词
     * @param modelId 目标模型 ID（允许与当前实例默认模型不同）
     * @return Token 流；调用方负责消费并在结束后关闭
     */
    Stream<String> stream(String prompt, String modelId);
}
