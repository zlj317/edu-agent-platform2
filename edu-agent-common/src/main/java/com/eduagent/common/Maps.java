package com.eduagent.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 轻量 Map / List 构造辅助，用于控制台演示数据的可读定义。
 *
 * <p>使用场景：在控制台/演示接口中快速拼装一次性、小规模的结构化数据，
 * 避免为此定义专门的 DTO；Map 保持插入顺序以保证输出稳定可读。</p>
 *
 * <p>约束：仅建议用于数据量小且无需跨层传输的场合，核心业务链路应使用明确的模型类型。</p>
 */
public final class Maps {

    /** 工具类禁止实例化。 */
    private Maps() {
    }

    /**
     * 以键值对变长参数构造有序 Map。
     *
     * @param kv 交替排列的「键, 值」序列，例如 {@code of("a", 1, "b", 2)}；键会统一转为字符串
     * @return 按入参顺序保存键值对的 {@link LinkedHashMap}
     */
    public static Map<String, Object> of(Object... kv) {
        // 保持插入顺序，保证控制台输出稳定、便于阅读
        Map<String, Object> m = new LinkedHashMap<>();
        // 每次前进 2 个元素（一键一值）；末尾落单的键（无对应值）会被忽略
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    /**
     * 由变长参数构造可变 List。
     *
     * @param items 列表元素
     * @param <T>   元素类型
     * @return 包含全部入参的新 {@link ArrayList}（可变，区别于 {@code List.of} 的不可变列表）
     */
    @SafeVarargs
    public static <T> List<T> list(T... items) {
        List<T> list = new ArrayList<>();
        // 逐个加入，显式创建可变列表
        for (T item : items) {
            list.add(item);
        }
        return list;
    }
}
