package com.eduagent.common;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 轻量 ID 生成器。生产环境由雪花算法服务统一提供（见文档 4.2.3）。
 *
 * <p>使用场景：演示/本地环境生成可读 ID，格式为「前缀-时间戳-序号」或「前缀-随机串」。</p>
 *
 * <p>约束：依赖进程内自增序列与本机时间，多实例部署下不能保证全局唯一，
 * 因此仅用于非关键或单实例场景；生产主键应走统一发号服务。</p>
 */
public final class Ids {

    /** 进程内自增序列，初始值随机取 [1000, 9000)，降低多实例重启后的碰撞概率。 */
    private static final AtomicLong SEQ = new AtomicLong(ThreadLocalRandom.current().nextInt(1000, 9000));
    /** 时间戳格式：yyMMddHHmmss（年-月-日-时-分-秒），用于在 ID 中携带时间信息。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    /** 工具类禁止实例化。 */
    private Ids() {
    }

    /**
     * 生成带业务前缀的业务 ID。
     *
     * @param prefix 业务前缀，如 "conv"、"msg"
     * @return 形如 {@code prefix-yyMMddHHmmss-<36进制序号>} 的 ID
     */
    public static String of(String prefix) {
        // 秒级时间戳 + 36 进制自增序号，兼顾可读性与进程内唯一
        return prefix + "-" + LocalDateTime.now().format(TS) + "-" + Long.toString(SEQ.incrementAndGet(), 36);
    }

    /**
     * 生成链路追踪 ID。
     *
     * @return 形如 {@code tr-<毫秒时间戳36进制>-<随机16进制>} 的 traceId
     */
    public static String traceId() {
        // 毫秒时间戳 + 4 位随机 16 进制（范围 0x1000~0xfffe），降低同一毫秒内的碰撞概率
        return "tr-" + Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0xffff));
    }

    /**
     * 生成短 ID（取纳秒时间戳 36 进制的末尾若干位）。
     *
     * @param prefix 业务前缀
     * @param length 保留的末尾字符数；若实际长度不足则返回全部可用字符
     * @return 形如 {@code prefix-<截断后的36进制串>} 的短 ID
     */
    public static String shortId(String prefix, int length) {
        // 使用纳秒时间戳提高同一毫秒内的区分度
        String raw = Long.toString(System.nanoTime(), 36);
        // 从右侧截取 length 位；Math.max 防止 length 超过原串长度导致越界
        return prefix + "-" + raw.substring(Math.max(0, raw.length() - length));
    }
}
