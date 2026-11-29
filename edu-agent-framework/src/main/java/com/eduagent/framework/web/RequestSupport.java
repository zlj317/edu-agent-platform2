package com.eduagent.framework.web;

import com.eduagent.common.ApiException;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.security.SessionContext;

import java.util.List;
import java.util.Map;

/**
 * 控制台请求参数读取辅助。
 *
 * <p>用于从自由格式的 {@code Map<String,Object>} 请求体中安全读取各类参数：
 * 统一处理 null 体、类型转换失败与缺省值回退，避免 Controller 中出现重复的判空与转换代码。
 * 本类为纯静态工具类，不涉及鉴权；会话获取直接委托给 {@link SessionContext}。</p>
 */
public final class RequestSupport {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private RequestSupport() {
    }

    /**
     * 获取当前请求会话，未登录时抛出未授权异常。
     *
     * @return 当前登录会话
     * @throws ApiException 无会话时抛出 401
     */
    public static Session session() {
        return SessionContext.require();
    }

    /**
     * 读取字符串参数。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @param def  参数缺失时的默认值
     * @return 参数值的字符串形式；缺失时返回 def
     */
    public static String str(Map<String, Object> body, String key, String def) {
        // 请求体为空时视为参数缺失
        Object v = body == null ? null : body.get(key);
        return v == null ? def : String.valueOf(v);
    }

    /**
     * 读取整型参数，转换失败时回退默认值。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @param def  参数缺失或转换失败时的默认值
     * @return 解析后的整型值
     */
    public static int intVal(Map<String, Object> body, String key, int def) {
        Object v = body == null ? null : body.get(key);
        // 数值类型直接取 int 值，避免字符串往返转换
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            // 非数值类型尝试按字符串解析
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            // 解析失败（含 null）时回退默认值
            return def;
        }
    }

    /**
     * 读取长整型参数，转换失败时回退默认值。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @param def  参数缺失或转换失败时的默认值
     * @return 解析后的长整型值
     */
    public static long longVal(Map<String, Object> body, String key, long def) {
        Object v = body == null ? null : body.get(key);
        // 数值类型直接取 long 值
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            // 非数值类型尝试按字符串解析
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            // 解析失败（含 null）时回退默认值
            return def;
        }
    }

    /**
     * 读取布尔参数（按 Boolean.parseBoolean 规则，非 true 一律为 false）。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @param def  参数缺失时的默认值
     * @return 解析后的布尔值
     */
    public static boolean bool(Map<String, Object> body, String key, boolean def) {
        Object v = body == null ? null : body.get(key);
        return v == null ? def : Boolean.parseBoolean(String.valueOf(v));
    }

    /**
     * 读取字符串列表参数，统一转换为 String 列表。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @return 字符串列表；参数缺失或非列表时返回空列表
     */
    public static List<String> list(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        // 仅接受 List 类型，元素统一转为字符串
        if (v instanceof List<?> l) {
            return l.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    /**
     * 读取嵌套 Map 参数。
     *
     * @param body 请求体，可为 null
     * @param key  参数名
     * @return 嵌套 Map；参数缺失或非 Map 时返回空 Map
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        // 仅接受 Map 类型，其余情况返回空 Map 以避免下游判空
        return v instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }
}
