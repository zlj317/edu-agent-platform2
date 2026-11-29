package com.eduagent.framework.redis;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 序列化配置。
 *
 * <p>Spring Boot 默认已提供 {@code StringRedisTemplate}（Key/Value 均为字符串），
 * 本配置额外提供一个 Key 为字符串、Value 为 Jackson JSON 的 {@code RedisTemplate<String,Object>}，
 * 便于缓存普通对象。</p>
 */
@Configuration
public class RedisConfig {

    /**
     * 构造 Jackson 序列化的 RedisTemplate。
     *
     * @param connectionFactory Redis 连接工厂
     * @return Key 使用字符串、Value 使用 JSON 的 RedisTemplate
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        // Key 统一使用字符串序列化，便于 redis-cli 直接阅读
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        // Value 使用通用 Jackson 序列化，保留对象类型信息以支持反序列化
        // Boot 4 使用 Jackson 3，对应 Spring Data Redis 4 的 GenericJacksonJsonRedisSerializer
        GenericJacksonJsonRedisSerializer jsonSerializer =
                new GenericJacksonJsonRedisSerializer(JsonMapper.builder().build());
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        // 初始化序列化器，避免首次使用时才懒加载
        template.afterPropertiesSet();
        return template;
    }
}
