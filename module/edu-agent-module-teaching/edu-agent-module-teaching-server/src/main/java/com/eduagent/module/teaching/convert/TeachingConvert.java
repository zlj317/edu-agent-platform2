package com.eduagent.module.teaching.convert;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 教学模块通用转换工具：JSON 序列化、数值与时间格式化、逗号串拆分。
 *
 * <p>转换器只做无状态的数据形态处理，不访问数据库，保持 DO / BO / VO 之间的边界清晰。</p>
 */
public final class TeachingConvert {

    /** JSON 序列化器（仅处理本模块的简单结构）。 */
    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    /** 秒级时间格式。 */
    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 分钟级时间格式。 */
    public static final DateTimeFormatter TS_MINUTE = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    /** 私有构造函数，禁止实例化。 */
    private TeachingConvert() {
    }

    /**
     * 对象序列化为 JSON。
     *
     * @param value 待序列化对象
     * @return JSON 字符串；序列化失败时抛出运行时异常
     */
    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("教学数据序列化失败", e);
        }
    }

    /**
     * 读取 JSON 数组为指定类型的列表。
     *
     * @param json JSON 字符串
     * @param type 元素类型
     * @param <T>  元素类型
     * @return 列表；为空或解析失败时返回空列表
     */
    public static <T> List<T> readList(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, type));
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 读取 JSON 对象为指定类型。
     *
     * @param json JSON 字符串
     * @param type 目标类型
     * @param <T>  目标类型
     * @return 反序列化结果；为空或解析失败时返回 null
     */
    public static <T> T read(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 读取 JSON 对象为 Map 列表。
     *
     * @param json JSON 字符串
     * @return Map 列表；解析失败时返回空列表
     */
    public static List<java.util.Map<String, Object>> readMapList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<List<java.util.Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 四舍五入保留 1 位小数。
     *
     * @param value 原始值
     * @return 保留 1 位小数的结果
     */
    public static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * 四舍五入为整数。
     *
     * @param value 原始值
     * @return 整数结果
     */
    public static int round0(double value) {
        return (int) Math.round(value);
    }

    /**
     * 将数值限制在闭区间内。
     *
     * @param value 原始值
     * @param min   最小值
     * @param max   最大值
     * @return 限制后的值
     */
    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 拆分英文逗号分隔字符串。
     *
     * @param value 逗号分隔字符串
     * @return 字符串列表；为空时返回空列表
     */
    public static List<String> splitCsv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
    }

    /**
     * 拼接字符串列表为英文逗号分隔字符串。
     *
     * @param values 字符串列表
     * @return 逗号分隔字符串；为空时返回 null
     */
    public static String joinCsv(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(",", values);
    }

    /**
     * 当前时间展示串（yyyy-MM-dd HH:mm:ss）。
     *
     * @return 当前时间
     */
    public static String now() {
        return LocalDateTime.now().format(TS);
    }

    /**
     * 生成“今天 / 昨天 / N 天前”的相对时间文案。
     *
     * @param time 创建时间
     * @return 相对时间文案
     */
    public static String relative(LocalDateTime time) {
        if (time == null) {
            return "";
        }
        LocalDate day = time.toLocalDate();
        LocalDate today = LocalDate.now();
        if (day.equals(today)) {
            return "今天";
        }
        if (day.equals(today.minusDays(1))) {
            return "昨天";
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(day, today);
        return days + " 天前";
    }

    /**
     * 生成“今天 HH:mm / 昨天 HH:mm / MM-dd HH:mm”的展示时间。
     *
     * @param time 创建时间
     * @return 展示时间
     */
    public static String displayTime(LocalDateTime time) {
        if (time == null) {
            return "";
        }
        LocalDate day = time.toLocalDate();
        LocalDate today = LocalDate.now();
        if (day.equals(today)) {
            return "今天 " + time.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        if (day.equals(today.minusDays(1))) {
            return "昨天 " + time.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        return time.format(TS_MINUTE);
    }

    /**
     * 构造去重后的字符串列表，保持首次出现顺序。
     *
     * @param values 原始列表
     * @return 去重列表
     */
    public static List<String> distinct(List<String> values) {
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (value != null && !result.contains(value)) {
                result.add(value);
            }
        }
        return result;
    }
}
