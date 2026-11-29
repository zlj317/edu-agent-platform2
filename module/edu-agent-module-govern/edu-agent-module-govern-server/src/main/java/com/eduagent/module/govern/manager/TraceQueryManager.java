package com.eduagent.module.govern.manager;

import com.eduagent.framework.skywalking.SkyWalkingClient;
import com.eduagent.module.chat.controller.admin.vo.TraceOverviewRespVO;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.chat.service.TraceQueryService;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 轨迹查询管理器：优先读取 SkyWalking OAP 真实链路，本地 chat trace_step 作为回退。
 *
 * <p>链路列表来自 OAP {@code queryBasicTraces}（当天、按耗时倒序，可查全部服务），
 * 详情来自 {@code queryTrace} 汇总的 Span 列表。接口字段与旧版保持一致：
 * traceId / conversationId / startedAt / durationMs / steps / status / entry / types，
 * 详情返回 {@link TraceStepRespVO}。OAP 无数据或不可用时回退到本地 {@link TraceQueryService}，
 * 保持原有行为不中断。</p>
 */
@Component
public class TraceQueryManager {

    /** 链路列表展示时间格式。 */
    private static final DateTimeFormatter HH_MM_SS = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** OAP Span 时间可能出现的完整日期时间格式。 */
    private static final DateTimeFormatter DATE_TIME_MILLIS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /** OAP Span 时间可能出现的无毫秒格式。 */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 中间件内部 Span 前缀：这些不是用户发起的入口调用，列在链路列表里属于噪音。
     */
    private static final List<String> NOISE_PREFIXES = List.of(
            "HikariCP/", "Lettuce/", "Mysql/JDBC/", "JDBC/", "Redis/", "Elasticsearch/",
            "Kafka/", "RabbitMQ/", "RocketMQ/"
    );

    /** 查询 Span 数量的并发线程池（守护线程，避免影响应用关闭）。 */
    private static final java.util.concurrent.ExecutorService SPAN_COUNT_POOL =
            java.util.concurrent.Executors.newFixedThreadPool(8, runnable -> {
                Thread thread = new Thread(runnable, "oap-span-count");
                thread.setDaemon(true);
                return thread;
            });

    /** 本地轨迹查询服务。 */
    private final TraceQueryService traceQueryService;

    /** SkyWalking OAP 客户端。 */
    private final SkyWalkingClient skyWalkingClient;

    /**
     * 构造函数。
     *
     * @param traceQueryService 本地轨迹查询服务
     * @param skyWalkingClient  SkyWalking 客户端
     */
    public TraceQueryManager(TraceQueryService traceQueryService, SkyWalkingClient skyWalkingClient) {
        this.traceQueryService = traceQueryService;
        this.skyWalkingClient = skyWalkingClient;
    }

    /**
     * 查询最近链路概览。
     *
     * <p>优先查询 OAP 全量链路；OAP 无数据或不可用时回退本地 chat trace_step 聚合结果。</p>
     *
     * @param limit 链路数上限
     * @return 链路概览列表
     */
    public List<Map<String, Object>> recentTraces(int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> rows = oapTraces(size);
        if (!rows.isEmpty()) {
            return rows;
        }
        List<TraceOverviewRespVO> local = traceQueryService.recentTraces(size);
        for (TraceOverviewRespVO trace : local) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("traceId", trace.traceId());
            row.put("conversationId", trace.conversationId());
            row.put("startedAt", trace.startedAt());
            row.put("durationMs", trace.durationMs());
            row.put("steps", trace.steps());
            row.put("status", trace.status());
            row.put("entry", trace.entry());
            row.put("types", trace.types());
            rows.add(row);
        }
        return rows;
    }

    /**
     * 查询单条链路步骤明细。
     *
     * <p>优先用 OAP {@code queryTrace} 的 Span 组装步骤；OAP 无该链路或不可用时回退本地 trace_step。</p>
     *
     * @param traceId 链路 ID
     * @return 步骤列表
     */
    public List<TraceStepRespVO> traceDetail(String traceId) {
        List<Map<String, Object>> spans = skyWalkingClient.queryTrace(traceId);
        if (spans.isEmpty()) {
            return traceQueryService.traceDetail(traceId);
        }
        // 按 Span 开始时间升序，保证时间线顺序与实际调用先后一致
        spans.sort(Comparator.comparingLong(span -> toEpochMillis(span.get("startTime"))));
        List<TraceStepRespVO> steps = new ArrayList<>();
        int stepNo = 1;
        for (Map<String, Object> span : spans) {
            String id = stringOf(span.get("spanId"));
            String spanTraceId = stringOf(span.get("traceId"));
            String type = firstNonBlank(stringOf(span.get("layer")), stringOf(span.get("type")), "SPAN");
            String name = firstNonBlank(stringOf(span.get("endpointName")),
                    stringOf(span.get("component")), stringOf(span.get("serviceCode")), "-");
            long duration = Math.max(0L,
                    toEpochMillis(span.get("endTime")) - toEpochMillis(span.get("startTime")));
            String status = Boolean.TRUE.equals(span.get("isError")) ? "失败" : "成功";
            String createdAt = formatEpoch(toEpochMillis(span.get("startTime")));
            steps.add(new TraceStepRespVO(id, spanTraceId.isBlank() ? traceId : spanTraceId,
                    stringOf(span.get("segmentId")), stepNo++, type, name, null, null,
                    duration, status, createdAt));
        }
        return steps;
    }

    /**
     * 从 SkyWalking OAP 查询链路概览。
     *
     * <p>OAP 的 {@code queryBasicTraces} 以 Segment 为单位返回，中间件内部调用（HikariCP、Lettuce、
     * JDBC 等）也会出现在结果中。这里先按入口类型过滤噪音，再按 traceId 去重，
     * 最后并发调用 {@code queryTrace} 统计每条链路的真实 Span 数量。</p>
     *
     * @param limit 返回条数
     * @return 链路概览；OAP 不可用或无数据时返回空列表
     */
    private List<Map<String, Object>> oapTraces(int limit) {
        // 多取一些原始结果，抵消过滤与去重带来的数量损失
        int fetchSize = Math.min(Math.max(limit * 3, limit), 100);
        List<Map<String, Object>> traces = skyWalkingClient.queryBasicTraces(null, fetchSize);
        List<Map<String, Object>> candidates = new ArrayList<>();
        java.util.Set<String> seenTraceIds = new java.util.HashSet<>();
        for (Map<String, Object> trace : traces) {
            if (candidates.size() >= limit) {
                break;
            }
            String entry = firstOf(trace.get("endpointNames"));
            if (isNoise(entry)) {
                continue;
            }
            String traceId = firstOf(trace.get("traceIds"));
            if (traceId.isBlank()) {
                traceId = "sw-" + trace.get("start");
            }
            // 分布式链路可能由多个 Segment 组成，同一 traceId 只保留一条
            if (!seenTraceIds.add(traceId)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("traceId", traceId);
            row.put("conversationId", stringOf(trace.get("segmentId")));
            row.put("startedAt", formatEpoch(toEpochMillis(trace.get("start"))));
            row.put("durationMs", trace.get("duration") instanceof Number n ? n.longValue() : 0L);
            row.put("status", Boolean.TRUE.equals(trace.get("isError")) ? "失败" : "成功");
            row.put("entry", entry);
            row.put("types", List.of("OAP"));
            candidates.add(row);
        }
        // 并发统计 Span 数，避免逐条串行查询拖慢整页响应
        List<java.util.concurrent.CompletableFuture<Integer>> futures = new ArrayList<>();
        for (Map<String, Object> row : candidates) {
            String traceId = String.valueOf(row.get("traceId"));
            futures.add(java.util.concurrent.CompletableFuture.supplyAsync(
                    () -> skyWalkingClient.queryTrace(traceId).size(), SPAN_COUNT_POOL));
        }
        for (int i = 0; i < candidates.size(); i++) {
            int spanCount;
            try {
                spanCount = futures.get(i).get(2, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception e) {
                // 统计失败时退化为 1，保证列表可用
                spanCount = 1;
            }
            candidates.get(i).put("steps", Math.max(1, spanCount));
        }
        return candidates;
    }

    /**
     * 判断链路入口是否为中间件内部调用（噪音）。
     *
     * @param entry 入口名
     * @return true 表示应过滤
     */
    private boolean isNoise(String entry) {
        if (entry == null || entry.isBlank()) {
            return false;
        }
        for (String prefix : NOISE_PREFIXES) {
            if (entry.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 取列表首个元素并转字符串。
     *
     * @param value 原始值（通常是数组）
     * @return 首元素字符串；非数组或空数组返回空串
     */
    private String firstOf(Object value) {
        if (value instanceof List<?> list && !list.isEmpty() && list.get(0) != null) {
            return String.valueOf(list.get(0));
        }
        return "";
    }

    /**
     * 返回第一个非空白字符串。
     *
     * @param values 候选值
     * @return 首个非空白值；全部为空时返回空串（调用方已提供兜底值）
     */
    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    /**
     * 安全转换为字符串。
     *
     * @param value 原始值
     * @return 字符串；null 返回空串
     */
    private String stringOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 把 OAP 的时间字段解析为毫秒时间戳。
     *
     * <p>兼容数值时间戳、{@code yyyy-MM-dd HH:mm:ss[.SSS]} 以及带时区的 ISO 字符串，
     * 无法解析时返回 0，避免单条脏数据影响整页。</p>
     *
     * @param value 时间字段
     * @return 毫秒时间戳；无法解析返回 0
     */
    private long toEpochMillis(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            // 非纯数字，继续按日期时间格式解析
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME_MILLIS)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 尝试无毫秒格式
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 尝试 ISO 带时区格式，例如 2026-11-29T00:00:00.000+0800
        }
        try {
            return java.time.OffsetDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ"))
                    .toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 无法识别的时间格式，降级为 0
        }
        try {
            return java.time.OffsetDateTime.parse(text)
                    .toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            return 0L;
        }
    }

    /**
     * 把毫秒时间戳格式化为 HH:mm:ss。
     *
     * @param epochMillis 毫秒时间戳
     * @return 展示时间；时间戳为 0 时返回 "-"
     */
    private String formatEpoch(long epochMillis) {
        if (epochMillis <= 0) {
            return "-";
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault()).format(HH_MM_SS);
    }
}
