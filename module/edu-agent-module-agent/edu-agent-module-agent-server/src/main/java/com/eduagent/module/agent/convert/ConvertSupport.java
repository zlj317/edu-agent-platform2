package com.eduagent.module.agent.convert;

import java.util.Arrays;
import java.util.List;

/**
 * 转换辅助工具：统一处理逗号分隔字符串与列表之间的互转。
 */
public final class ConvertSupport {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private ConvertSupport() {
    }

    /**
     * 把英文逗号分隔字符串拆分为列表。
     *
     * @param value 逗号分隔字符串，可为 null
     * @return 去空白后的列表；为空时返回空列表
     */
    public static List<String> split(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    /**
     * 把列表拼接为英文逗号分隔字符串。
     *
     * @param values 字符串列表，可为 null
     * @return 逗号分隔字符串；为空时返回 null
     */
    public static String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(",", values);
    }
}
