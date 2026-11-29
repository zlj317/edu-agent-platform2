package com.eduagent.framework.monitor;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行时指标注册表：按组件名记录调用次数、错误数、耗时并输出 QPS / P95 / 错误率快照。
 *
 * <p>实现要点：</p>
 * <ul>
 *   <li>使用 6 个 1 分钟滑动时间桶（至少覆盖最近 5 分钟），写入时按当前分钟定位桶并自动滚动；</li>
 *   <li>每个桶保存计数、错误数、总耗时、最大耗时以及有上限的耗时样本，用于计算 P95；</li>
 *   <li>所有读写均线程安全，可在高并发请求线程中直接调用。</li>
 * </ul>
 */
@Component
public class RuntimeMetricsRegistry {

    /** 时间桶数量：6 个桶，每个 1 分钟，可覆盖最近 5~6 分钟。 */
    private static final int BUCKET_COUNT = 6;
    /** 单个时间桶的时长（毫秒）。 */
    private static final long BUCKET_MILLIS = 60_000L;
    /** 每个桶保留的耗时样本上限，避免长时间运行导致内存膨胀。 */
    private static final int MAX_SAMPLES_PER_BUCKET = 2_000;
    /** 统计窗口（分钟）：快照聚合最近 5 分钟的数据。 */
    private static final int WINDOW_MINUTES = 5;

    /** 组件名 -> 组件统计，使用并发 Map 保证多线程写入安全。 */
    private final Map<String, ComponentStat> stats = new ConcurrentHashMap<>();

    /**
     * 记录一次组件调用。
     *
     * @param component  组件名，例如 http.server、redis、mysql、skywalking
     * @param costMillis 本次调用耗时（毫秒，负数按 0 处理）
     * @param success    是否成功，false 时累加错误数
     */
    public void record(String component, long costMillis, boolean success) {
        if (component == null || component.isBlank()) {
            return;
        }
        // 组件首次出现时创建统计对象；cost 归一化为非负数
        stats.computeIfAbsent(component, key -> new ComponentStat()).record(Math.max(0L, costMillis), success);
    }

    /**
     * 生成指定组件的指标快照。
     *
     * @param component 组件名
     * @return 指标快照；组件尚无数据时返回全 0 快照
     */
    public ComponentSnapshot snapshot(String component) {
        ComponentStat stat = stats.get(component);
        return stat == null ? emptySnapshot(component) : stat.snapshot(component);
    }

    /**
     * 生成全部组件的指标快照。
     *
     * @return 组件名 -> 指标快照（保持插入顺序）
     */
    public Map<String, ComponentSnapshot> snapshotAll() {
        Map<String, ComponentSnapshot> result = new LinkedHashMap<>();
        // 按组件名排序，保证多次调用输出顺序稳定
        stats.keySet().stream().sorted().forEach(name -> result.put(name, snapshot(name)));
        return result;
    }

    /**
     * 构造无数据时的空快照。
     *
     * @param component 组件名
     * @return 全 0 快照
     */
    private ComponentSnapshot emptySnapshot(String component) {
        return new ComponentSnapshot(component, 0, 0, 0.0, 0, 0.0, 0, 0, 0);
    }

    /**
     * 单个组件的指标快照。
     *
     * @param component   组件名
     * @param calls       窗口内调用次数
     * @param errors      窗口内错误次数
     * @param qps         最近一分钟的近似 QPS
     * @param p95Millis   P95 耗时（毫秒）
     * @param errorRate   错误率（百分比，0~100）
     * @param maxMillis   窗口内最大耗时（毫秒）
     * @param avgMillis   窗口内平均耗时（毫秒）
     * @param totalMillis 窗口内总耗时（毫秒）
     */
    public record ComponentSnapshot(String component, long calls, long errors, double qps, long p95Millis,
                                    double errorRate, long maxMillis, long avgMillis, long totalMillis) {
    }

    /**
     * 组件统计：持有固定数量的滚动时间桶。
     */
    private static final class ComponentStat {

        /** 时间桶数组，下标为「分钟数 % 桶数量」。 */
        private final Bucket[] buckets = new Bucket[BUCKET_COUNT];

        /**
         * 构造统计对象并初始化所有时间桶。
         */
        private ComponentStat() {
            for (int i = 0; i < BUCKET_COUNT; i++) {
                buckets[i] = new Bucket();
            }
        }

        /**
         * 记录一次调用到当前分钟对应的时间桶。
         *
         * @param costMillis 调用耗时（毫秒）
         * @param success    是否成功
         */
        private void record(long costMillis, boolean success) {
            long minute = System.currentTimeMillis() / BUCKET_MILLIS;
            // 同一分钟固定落在同一个桶，超出桶数量后自动覆盖最旧数据
            Bucket bucket = buckets[(int) (minute % BUCKET_COUNT)];
            synchronized (bucket) {
                if (bucket.minute != minute) {
                    // 桶已过期：重置后作为当前分钟的新桶
                    bucket.reset(minute);
                }
                bucket.count++;
                if (!success) {
                    bucket.errors++;
                }
                bucket.totalMillis += costMillis;
                bucket.maxMillis = Math.max(bucket.maxMillis, costMillis);
                // 样本数达到上限后不再追加，保证内存可控
                if (bucket.samples.size() < MAX_SAMPLES_PER_BUCKET) {
                    bucket.samples.add(costMillis);
                }
            }
        }

        /**
         * 聚合窗口内的所有时间桶并生成快照。
         *
         * @param component 组件名
         * @return 指标快照
         */
        private ComponentSnapshot snapshot(String component) {
            long nowMillis = System.currentTimeMillis();
            long nowMinute = nowMillis / BUCKET_MILLIS;
            long calls = 0;
            long errors = 0;
            long totalMillis = 0;
            long maxMillis = 0;
            long currentMinuteCalls = 0;
            List<Long> samples = new ArrayList<>();
            // 仅聚合最近 WINDOW_MINUTES 分钟内的桶
            for (Bucket bucket : buckets) {
                synchronized (bucket) {
                    if (bucket.minute <= nowMinute - WINDOW_MINUTES) {
                        continue;
                    }
                    calls += bucket.count;
                    errors += bucket.errors;
                    totalMillis += bucket.totalMillis;
                    maxMillis = Math.max(maxMillis, bucket.maxMillis);
                    samples.addAll(bucket.samples);
                    if (bucket.minute == nowMinute) {
                        currentMinuteCalls = bucket.count;
                    }
                }
            }
            // QPS 近似值：当前分钟调用次数 / 当前分钟已过秒数
            double elapsedSeconds = Math.max(1.0, (nowMillis % BUCKET_MILLIS) / 1000.0);
            double qps = currentMinuteCalls / elapsedSeconds;
            double errorRate = calls == 0 ? 0.0 : errors * 100.0 / calls;
            long avgMillis = calls == 0 ? 0 : totalMillis / calls;
            long p95 = percentile95(samples);
            return new ComponentSnapshot(component, calls, errors, round(qps), p95, round(errorRate),
                    maxMillis, avgMillis, totalMillis);
        }

        /**
         * 计算样本的 P95（向上取整定位），无样本时返回 0。
         *
         * @param samples 耗时样本
         * @return P95 耗时（毫秒）
         */
        private long percentile95(List<Long> samples) {
            if (samples.isEmpty()) {
                return 0;
            }
            samples.sort(Comparator.naturalOrder());
            int index = (int) Math.ceil(samples.size() * 0.95) - 1;
            // 防止浮点误差导致下标越界
            index = Math.max(0, Math.min(index, samples.size() - 1));
            return samples.get(index);
        }

        /**
         * 保留两位小数，便于日志与接口阅读。
         *
         * @param value 原始值
         * @return 保留两位小数后的值
         */
        private double round(double value) {
            return Math.round(value * 100.0) / 100.0;
        }
    }

    /**
     * 一分钟时间桶。
     */
    private static final class Bucket {

        /** 桶所属分钟（epoch 分钟数），Long.MIN_VALUE 表示未使用。 */
        private long minute = Long.MIN_VALUE;
        /** 调用次数。 */
        private long count;
        /** 错误次数。 */
        private long errors;
        /** 总耗时（毫秒）。 */
        private long totalMillis;
        /** 最大耗时（毫秒）。 */
        private long maxMillis;
        /** 耗时样本，用于计算 P95。 */
        private final List<Long> samples = new ArrayList<>();

        /**
         * 把桶重置为指定分钟的空桶。
         *
         * @param newMinute 新的分钟标记
         */
        private void reset(long newMinute) {
            minute = newMinute;
            count = 0;
            errors = 0;
            totalMillis = 0;
            maxMillis = 0;
            samples.clear();
        }
    }
}
