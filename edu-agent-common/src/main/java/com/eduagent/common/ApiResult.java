package com.eduagent.common;

/**
 * 统一返回结构：所有 OpenAPI / 控制台接口共用。
 *
 * <p>约定：success=true 时 code 固定为 "OK"、message 为 "success"；失败时 data 为 null，
 * 由 code 标识具体错误类型。timestamp 为毫秒级时间戳，便于排查响应时序问题。</p>
 *
 * @param success   是否成功
 * @param code      业务码，成功为 "OK"，失败为具体错误码
 * @param message   提示信息
 * @param data      业务数据，失败时为 null
 * @param timestamp 响应生成时间（毫秒时间戳）
 * @param <T>       业务数据类型
 */
public record ApiResult<T>(boolean success, String code, String message, T data, long timestamp) {

    /**
     * 构造成功响应。
     *
     * @param data 业务数据
     * @param <T>  业务数据类型
     * @return 成功响应
     */
    public static <T> ApiResult<T> ok(T data) {
        // 成功统一使用 code=OK、message=success，并记录当前毫秒时间戳
        return new ApiResult<>(true, "OK", "success", data, System.currentTimeMillis());
    }

    /**
     * 构造无数据的成功响应。
     *
     * @param <T> 业务数据类型
     * @return 成功响应，data 为 null
     */
    public static <T> ApiResult<T> ok() {
        return ok(null);
    }

    /**
     * 构造失败响应。
     *
     * @param code    业务错误码
     * @param message 错误描述
     * @param <T>     业务数据类型
     * @return 失败响应，data 为 null
     */
    public static <T> ApiResult<T> fail(String code, String message) {
        return new ApiResult<>(false, code, message, null, System.currentTimeMillis());
    }
}
