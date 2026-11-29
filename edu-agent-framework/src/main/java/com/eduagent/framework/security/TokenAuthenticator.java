package com.eduagent.framework.security;

/**
 * 令牌认证扩展点。
 *
 * <p>框架层的 {@link AuthFilter} 只依赖该接口，把「令牌 → 会话」的具体实现（Redis、数据库、JWT 等）
 * 下沉到业务模块，避免框架反向依赖认证服务。</p>
 */
public interface TokenAuthenticator {

    /**
     * 校验并解析令牌。
     *
     * @param token 请求携带的令牌（可能为空或非法）
     * @return 解析成功返回会话；令牌为空、无效或已过期时返回 {@code null}
     */
    Session authenticate(String token);
}
