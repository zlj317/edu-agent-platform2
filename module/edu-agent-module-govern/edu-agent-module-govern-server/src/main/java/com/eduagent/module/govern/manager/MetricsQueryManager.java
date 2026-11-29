package com.eduagent.module.govern.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 指标查询管理器：从运行时注册表、JVM、Redis 与 Actuator 采集真实指标。
 *
 * <p>指标口径：</p>
 * <ul>
 *   <li>QPS / P95 / 错误率：来自 {@link RuntimeMetricsRegistry} 的 5 分钟滚动桶，
 *       组件 {@code http.server}（agent-api）无流量时为 0；</li>
 *   <li>TTFT：以模型网关（model-gateway）P95 作为首 Token 时延近似；</li>
 *   <li>CPU / 内存：JVM {@code OperatingSystemMXBean} 进程 CPU 与堆内存使用率；</li>
 *   <li>历史曲线：后台每分钟采样一次，保存在内存并异步持久化到 Redis，
 *       重启后可恢复最近 3 小时的真实采样，不使用任何随机数。</li>
 * </ul>
 */
@Component
public class MetricsQueryManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(MetricsQueryManager.class);

    /** 历史采样 Redis 键。 */
    private static final String HISTORY_KEY = "eduagent:govern:metrics:history";

    /** 历史样本保留分钟数。 */
    private static final int HISTORY_MINUTES = 180;

    /** 单个 5 分钟桶的分钟数。 */
    private static final long BUCKET_MINUTES = 5L;

    /** 时间标签格式。 */
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metricsRegistry;

    /** Redis 字符串模板。 */
    private final StringRedisTemplate redisTemplate;

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;

    /** 基础设施探活管理器，用于采集 MySQL / Redis 实时延迟。 */
    private final InfraHealthManager infraHealthManager;

    /** 分钟 → 采样点。 */
    private final ConcurrentSkipListMap<Long, MetricsSample> history = new ConcurrentSkipListMap<>();

    /** 后台采样线程，daemon 模式避免阻止应用退出。 */
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "govern-metrics-sampler");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 构造函数。
     *
     * @param metricsRegistry 运行时指标注册表
     * @param redisTemplate      Redis 模板
     * @param objectMapper       JSON 解析器
     * @param infraHealthManager 基础设施探活管理器
     */
    public MetricsQueryManager(RuntimeMetricsRegistry metricsRegistry, StringRedisTemplate redisTemplate,
                               ObjectMapper objectMapper, InfraHealthManager infraHealthManager) {
        this.metricsRegistry = metricsRegistry;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.infraHealthManager = infraHealthManager;
    }

    /**
     * 启动时恢复 Redis 历史并启动分钟级采样。
     */
    @PostConstruct
    public void start() {
        restoreHistory();
        sampleNow();
        scheduler.scheduleAtFixedRate(this::safeSample, 60, 60, TimeUnit.SECONDS);
    }

    /**
     * 停止采样线程。
     */
    @PreDestroy
    public void stop() {
        scheduler.shutdownNow();
    }

    /**
     * 指标采样点。
     *
     * @param minute    所属分钟（epoch 分钟）
     * @param qps       每分钟请求数折算的 QPS
     * @param p95       接口 P95（毫秒）
     * @param ttft      首 Token P95（毫秒，取模型网关）
     * @param errorRate 错误率（小数 0~1）
     * @param cpu       进程 CPU 使用率（百分比）
     * @param memory    堆内存使用率（百分比）
     * @param dbLatency MySQL 实时探活耗时（毫秒）
     * @param redisLatency Redis 实时探活耗时（毫秒）
     */
    public record MetricsSample(long minute, double qps, long p95, long ttft,
                                double errorRate, double cpu, double memory,
                                long dbLatency, long redisLatency) {
    }

    /**
     * 采集当前分钟的真实指标。
     *
     * @return 当前采样点
     */
    public MetricsSample sampleNow() {
        long minute = System.currentTimeMillis() / 60_000L;
        RuntimeMetricsRegistry.ComponentSnapshot api = metricsRegistry.snapshot("http.server");
        RuntimeMetricsRegistry.ComponentSnapshot model = metricsRegistry.snapshot("model-gateway");
        double cpu = processCpuPercent();
        double memory = heapUsedPercent();
        // MySQL / Redis 每分钟真实探活一次（探活结果自身带 10 秒缓存）
        long dbLatency = infraHealthManager.probe(InfraHealthManager.MYSQL).latencyMs();
        long redisLatency = infraHealthManager.probe(InfraHealthManager.REDIS).latencyMs();
        MetricsSample sample = new MetricsSample(minute, round2(api.qps()), api.p95Millis(),
                model.p95Millis(), round3(api.errorRate() / 100.0), round1(cpu), round1(memory),
                dbLatency, redisLatency);
        history.put(minute, sample);
        // 仅保留最近 3 小时样本，防止长期运行内存膨胀
        while (!history.isEmpty() && history.firstKey() < minute - HISTORY_MINUTES) {
            history.pollFirstEntry();
        }
        return sample;
    }

    /**
     * 生成最近一段时间的 5 分钟粒度指标曲线。
     *
     * @param points 期望点数，夹在 12~48
     * @return 指标曲线（time / qps / ttft / p95 / errorRate / cpu / memory）
     */
    public List<Map<String, Object>> series(int points) {
        int n = Math.max(12, Math.min(points, 48));
        sampleNow();
        long nowMinute = System.currentTimeMillis() / 60_000L;
        List<Map<String, Object>> rows = new ArrayList<>(n);
        for (int i = n - 1; i >= 0; i--) {
            long end = nowMinute - i * BUCKET_MINUTES;
            long start = end - (BUCKET_MINUTES - 1);
            // 取出该 5 分钟桶内的全部采样并求平均；无采样则返回全 0
            List<MetricsSample> bucket = new ArrayList<>(history.subMap(start, true, end, true).values());
            if (bucket.isEmpty()) {
                rows.add(point(end, 0.0, 0L, 0L, 0.0, 0.0, 0.0, 0L, 0L));
                continue;
            }
            double qps = bucket.stream().mapToDouble(MetricsSample::qps).average().orElse(0);
            double p95 = bucket.stream().mapToLong(MetricsSample::p95).average().orElse(0);
            double ttft = bucket.stream().mapToLong(MetricsSample::ttft).average().orElse(0);
            double errorRate = bucket.stream().mapToDouble(MetricsSample::errorRate).average().orElse(0);
            double cpu = bucket.stream().mapToDouble(MetricsSample::cpu).average().orElse(0);
            double memory = bucket.stream().mapToDouble(MetricsSample::memory).average().orElse(0);
            double dbLatency = bucket.stream().mapToLong(MetricsSample::dbLatency).average().orElse(0);
            double redisLatency = bucket.stream().mapToLong(MetricsSample::redisLatency).average().orElse(0);
            rows.add(point(end, round1(qps), Math.round(p95), Math.round(ttft),
                    round3(errorRate), round1(cpu), round1(memory),
                    Math.round(dbLatency), Math.round(redisLatency)));
        }
        return rows;
    }

    /**
     * 构造单个曲线点。
     *
     * @param minute    分钟
     * @param qps       QPS
     * @param p95       P95
     * @param ttft      TTFT
     * @param errorRate 错误率（小数）
     * @param cpu       CPU 百分比
     * @param memory    内存百分比
     * @return 曲线点
     */
    private Map<String, Object> point(long minute, double qps, long p95, long ttft,
                                      double errorRate, double cpu, double memory,
                                      long dbLatency, long redisLatency) {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        LocalDateTime time = LocalDateTime.ofInstant(Instant.ofEpochMilli(minute * 60_000L),
                ZoneId.systemDefault());
        row.put("time", time.format(HH_MM));
        row.put("qps", qps);
        row.put("ttft", ttft);
        row.put("p95", p95);
        row.put("errorRate", errorRate);
        row.put("cpu", cpu);
        row.put("memory", memory);
        row.put("dbLatency", dbLatency);
        row.put("redisLatency", redisLatency);
        return row;
    }

    /**
     * 获取当前接口指标快照（agent-api）。
     *
     * @return 指标快照
     */
    public RuntimeMetricsRegistry.ComponentSnapshot apiSnapshot() {
        return metricsRegistry.snapshot("http.server");
    }

    /**
     * 获取指定组件指标快照。
     *
     * @param component 组件名
     * @return 指标快照
     */
    public RuntimeMetricsRegistry.ComponentSnapshot snapshot(String component) {
        return metricsRegistry.snapshot(component);
    }

    /**
     * 进程 CPU 使用率（百分比）。
     *
     * @return CPU 使用率；无法获取时返回 0
     */
    public double processCpuPercent() {
        try {
            java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean os) {
                double load = os.getProcessCpuLoad();
                return load < 0 ? 0.0 : load * 100.0;
            }
        } catch (Exception e) {
            log.debug("读取进程 CPU 失败：{}", e.getMessage());
        }
        return 0.0;
    }

    /**
     * JVM 堆内存使用率（百分比）。
     *
     * @return 使用率
     */
    public double heapUsedPercent() {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        long max = runtime.maxMemory();
        return max <= 0 ? 0.0 : used * 100.0 / max;
    }

    /**
     * 安全采样：异常不中断后台线程。
     */
    private void safeSample() {
        try {
            sampleNow();
            persistHistory();
        } catch (Exception e) {
            log.debug("指标采样失败：{}", e.getMessage());
        }
    }

    /**
     * 持久化历史样本到 Redis（失败静默）。
     */
    private void persistHistory() {
        try {
            String json = objectMapper.writeValueAsString(new ArrayList<>(history.values()));
            redisTemplate.opsForValue().set(HISTORY_KEY, json, 3, TimeUnit.HOURS);
        } catch (Exception e) {
            log.debug("持久化指标历史失败：{}", e.getMessage());
        }
    }

    /**
     * 从 Redis 恢复历史样本（失败静默）。
     */
    private void restoreHistory() {
        try {
            String json = redisTemplate.opsForValue().get(HISTORY_KEY);
            if (json == null || json.isBlank()) {
                return;
            }
            List<MetricsSample> samples = objectMapper.readValue(json,
                    new TypeReference<List<MetricsSample>>() {
                    });
            for (MetricsSample sample : samples) {
                history.put(sample.minute(), sample);
            }
        } catch (Exception e) {
            log.debug("恢复指标历史失败：{}", e.getMessage());
        }
    }

    /**
     * 保留两位小数。
     *
     * @param value 原始值
     * @return 两位小数
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * 保留三位小数。
     *
     * @param value 原始值
     * @return 三位小数
     */
    private double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    /**
     * 保留一位小数。
     *
     * @param value 原始值
     * @return 一位小数
     */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
