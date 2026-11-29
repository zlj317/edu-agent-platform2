package com.eduagent.module.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 对话模块配置项。
 *
 * <p>集中管理 Redis 键前缀、缓存有效期与流式分片大小，便于不同环境按需调整；
 * 默认值与旧实现保持一致。</p>
 */
@Component
@ConfigurationProperties(prefix = "eduagent.chat")
public class ChatProperties {

    /** Redis 键统一前缀。 */
    private String redisPrefix = "eduagent:chat:";

    /** 模型语义缓存有效期（分钟）。 */
    private long cacheTtlMinutes = 30;

    /** 会话与消息缓存有效期（分钟）。 */
    private long conversationCacheMinutes = 10;

    /** 流式输出的文本分片长度（字符数）。 */
    private int streamChunkSize = 5;

    /** 获取 Redis 键前缀。 @return Redis 键前缀 */
    public String getRedisPrefix() { return redisPrefix; }

    /** 设置 Redis 键前缀。 @param redisPrefix Redis 键前缀 */
    public void setRedisPrefix(String redisPrefix) { this.redisPrefix = redisPrefix; }

    /** 获取模型缓存有效期（分钟）。 @return 有效期 */
    public long getCacheTtlMinutes() { return cacheTtlMinutes; }

    /** 设置模型缓存有效期（分钟）。 @param cacheTtlMinutes 有效期 */
    public void setCacheTtlMinutes(long cacheTtlMinutes) { this.cacheTtlMinutes = cacheTtlMinutes; }

    /** 获取会话缓存有效期（分钟）。 @return 有效期 */
    public long getConversationCacheMinutes() { return conversationCacheMinutes; }

    /** 设置会话缓存有效期（分钟）。 @param conversationCacheMinutes 有效期 */
    public void setConversationCacheMinutes(long conversationCacheMinutes) {
        this.conversationCacheMinutes = conversationCacheMinutes;
    }

    /** 获取流式分片长度。 @return 分片长度 */
    public int getStreamChunkSize() { return streamChunkSize; }

    /** 设置流式分片长度。 @param streamChunkSize 分片长度 */
    public void setStreamChunkSize(int streamChunkSize) { this.streamChunkSize = streamChunkSize; }
}
