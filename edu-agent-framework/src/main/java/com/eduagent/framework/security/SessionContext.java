package com.eduagent.framework.security;

import com.eduagent.common.ApiException;

/**
 * 请求级会话上下文，由鉴权过滤器写入并在请求结束后清理。
 *
 * <p>基于 ThreadLocal 实现，保证同一请求线程内可随处获取当前登录用户；
 * 使用方必须配合请求生命周期调用 {@link #clear()}，避免线程复用导致数据串号。</p>
 */
public final class SessionContext {

    /** 线程绑定的会话持有者，每个请求线程独立一份。 */
    private static final ThreadLocal<Session> HOLDER = new ThreadLocal<>();

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private SessionContext() {
    }

    /**
     * 绑定当前线程的会话。
     *
     * @param session 待绑定的会话
     */
    public static void set(Session session) {
        HOLDER.set(session);
    }

    /**
     * 获取当前线程会话，可能为 null（未登录或已清理）。
     *
     * @return 当前会话，可能为 null
     */
    public static Session get() {
        return HOLDER.get();
    }

    /**
     * 获取当前线程会话，未登录时直接抛出未授权异常。
     *
     * @return 当前会话（非 null）
     * @throws ApiException 无会话时抛出 401 未授权异常
     */
    public static Session require() {
        Session session = HOLDER.get();
        // 会话缺失说明未登录或已过期，统一抛 401
        if (session == null) {
            throw ApiException.unauthorized("未登录或登录已过期");
        }
        return session;
    }

    /**
     * 清理当前线程会话，应在请求结束时调用。
     */
    public static void clear() {
        // 移除 ThreadLocal，避免线程池复用导致会话串号
        HOLDER.remove();
    }
}
