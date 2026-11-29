package com.eduagent.module.govern.manager;

import com.eduagent.module.govern.dal.dataobject.ObsApiCatalogDO;
import com.eduagent.module.govern.dal.dataobject.ObsApiMetricSnapshotDO;
import com.eduagent.module.govern.dal.dataobject.ObsDependencyDO;
import com.eduagent.module.govern.dal.dataobject.ObsServiceMetricSnapshotDO;
import com.eduagent.module.govern.dal.dataobject.ObsSlowQueryDO;
import com.eduagent.module.govern.dal.mapper.ObsApiCatalogMapper;
import com.eduagent.module.govern.dal.mapper.ObsApiMetricSnapshotMapper;
import com.eduagent.module.govern.dal.mapper.ObsDependencyMapper;
import com.eduagent.module.govern.dal.mapper.ObsServiceMetricSnapshotMapper;
import com.eduagent.module.govern.dal.mapper.ObsSlowQueryMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 可观测性落库管理器：只负责把 SkyWalking OAP 返回的真实数据持久化到五张观测表。
 *
 * <p>所有写入均按「分钟级主键」做幂等插入：同一分钟内重复打开页面不会产生重复快照；
 * 任一写入异常只记录日志，不影响接口返回，保证 OAP 可用性优先。</p>
 */
@Component
public class ObservabilityPersistenceManager {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ObservabilityPersistenceManager.class);

    /** 秒级时间格式。 */
    private static final DateTimeFormatter SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** API 目录 Mapper。 */
    private final ObsApiCatalogMapper apiCatalogMapper;

    /** 服务指标快照 Mapper。 */
    private final ObsServiceMetricSnapshotMapper serviceSnapshotMapper;

    /** API 指标快照 Mapper。 */
    private final ObsApiMetricSnapshotMapper apiSnapshotMapper;

    /** 依赖关系 Mapper。 */
    private final ObsDependencyMapper dependencyMapper;

    /** 慢查询 Mapper。 */
    private final ObsSlowQueryMapper slowQueryMapper;

    /**
     * 构造函数。
     *
     * @param apiCatalogMapper      API 目录 Mapper
     * @param serviceSnapshotMapper 服务指标快照 Mapper
     * @param apiSnapshotMapper     API 指标快照 Mapper
     * @param dependencyMapper      依赖关系 Mapper
     * @param slowQueryMapper       慢查询 Mapper
     */
    public ObservabilityPersistenceManager(ObsApiCatalogMapper apiCatalogMapper,
                                           ObsServiceMetricSnapshotMapper serviceSnapshotMapper,
                                           ObsApiMetricSnapshotMapper apiSnapshotMapper,
                                           ObsDependencyMapper dependencyMapper,
                                           ObsSlowQueryMapper slowQueryMapper) {
        this.apiCatalogMapper = apiCatalogMapper;
        this.serviceSnapshotMapper = serviceSnapshotMapper;
        this.apiSnapshotMapper = apiSnapshotMapper;
        this.dependencyMapper = dependencyMapper;
        this.slowQueryMapper = slowQueryMapper;
    }

    /**
     * 写入服务指标快照（同一分钟幂等）。
     *
     * @param serviceName 服务名
     * @param rpm         RPM
     * @param sla         成功率百分比
     * @param apdex       APDEX（0~100）
     * @param avgResp     平均耗时（毫秒）
     * @param p95         P95（毫秒）
     * @param p99         P99（毫秒）
     * @param errorRate   错误率百分比
     * @param windowStart 窗口开始
     * @param windowEnd   窗口结束
     */
    public void saveServiceSnapshot(String serviceName, Double rpm, Double sla, Double apdex, Double avgResp,
                                    Double p95, Double p99, Double errorRate,
                                    String windowStart, String windowEnd) {
        if (serviceName == null || serviceName.isBlank()) {
            return;
        }
        String minute = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
        String id = hash(serviceName) + "-" + minute;
        try {
            if (serviceSnapshotMapper.selectById(id) != null) {
                return;
            }
            ObsServiceMetricSnapshotDO row = new ObsServiceMetricSnapshotDO();
            row.setId(id);
            row.setServiceName(serviceName);
            row.setRpm(rpm);
            row.setSla(sla);
            row.setApdex(apdex);
            row.setAvgRespTime(avgResp);
            row.setP95(p95);
            row.setP99(p99);
            row.setErrorRate(errorRate);
            row.setWindowStart(windowStart);
            row.setWindowEnd(windowEnd);
            row.setCollectedAt(LocalDateTime.now().format(SEC));
            serviceSnapshotMapper.insert(row);
        } catch (Exception e) {
            log.warn("写入服务指标快照失败：{}", e.getMessage());
        }
    }

    /**
     * 幂等写入 API 目录与 API 指标快照。
     *
     * @param serviceName 服务名
     * @param apis        API 行（需含 endpointId / endpointName / rpm / respTime / sla / errorRate）
     * @param windowStart 窗口开始
     * @param windowEnd   窗口结束
     */
    public void saveApis(String serviceName, List<Map<String, Object>> apis, String windowStart, String windowEnd) {
        if (serviceName == null || apis == null || apis.isEmpty()) {
            return;
        }
        String now = LocalDateTime.now().format(SEC);
        String minute = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
        for (Map<String, Object> api : apis) {
            String endpointId = stringOf(api.get("id"));
            String endpointName = stringOf(api.get("name"));
            if (endpointId.isBlank() || endpointName.isBlank()) {
                continue;
            }
            try {
                ObsApiCatalogDO catalog = apiCatalogMapper.selectById(endpointId);
                if (catalog == null) {
                    catalog = new ObsApiCatalogDO();
                    catalog.setId(endpointId);
                    catalog.setServiceName(serviceName);
                    catalog.setEndpointId(endpointId);
                    catalog.setEndpointName(endpointName);
                    catalog.setLastSeenAt(now);
                    apiCatalogMapper.insert(catalog);
                } else if (!now.equals(catalog.getLastSeenAt())) {
                    catalog.setLastSeenAt(now);
                    apiCatalogMapper.updateById(catalog);
                }
                String snapshotId = hash(endpointId) + "-" + minute;
                if (apiSnapshotMapper.selectById(snapshotId) == null) {
                    ObsApiMetricSnapshotDO row = new ObsApiMetricSnapshotDO();
                    row.setId(snapshotId);
                    row.setServiceName(serviceName);
                    row.setEndpointId(endpointId);
                    row.setEndpointName(endpointName);
                    row.setRpm(doubleOf(api.get("rpm")));
                    row.setRespTime(doubleOf(api.get("respTime")));
                    row.setSla(doubleOf(api.get("sla")));
                    row.setErrorRate(doubleOf(api.get("errorRate")));
                    row.setWindowStart(windowStart);
                    row.setWindowEnd(windowEnd);
                    row.setCollectedAt(now);
                    apiSnapshotMapper.insert(row);
                }
            } catch (Exception e) {
                log.warn("写入 API 观测数据失败：{}", e.getMessage());
            }
        }
    }

    /**
     * 写入依赖关系快照（按窗口幂等）。
     *
     * @param dependencies 依赖行（source / target / sourceType / targetType / calls / latency / errorRate）
     * @param windowStart  窗口开始
     * @param windowEnd    窗口结束
     */
    public void saveDependencies(List<Map<String, Object>> dependencies, String windowStart, String windowEnd) {
        if (dependencies == null || dependencies.isEmpty()) {
            return;
        }
        String now = LocalDateTime.now().format(SEC);
        String minute = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
        for (Map<String, Object> dep : dependencies) {
            String source = stringOf(dep.get("sourceName"));
            String target = stringOf(dep.get("targetName"));
            if (source.isBlank() || target.isBlank()) {
                continue;
            }
            String id = hash(source + "->" + target) + "-" + minute;
            try {
                if (dependencyMapper.selectById(id) != null) {
                    continue;
                }
                ObsDependencyDO row = new ObsDependencyDO();
                row.setId(id);
                row.setSourceName(source);
                row.setTargetName(target);
                row.setSourceType(stringOf(dep.get("sourceType")));
                row.setTargetType(stringOf(dep.get("targetType")));
                row.setCalls(longOf(dep.get("calls")));
                row.setLatency(longOf(dep.get("latency")));
                row.setErrorRate(doubleOf(dep.get("errorRate")));
                row.setWindowStart(windowStart);
                row.setWindowEnd(windowEnd);
                row.setCollectedAt(now);
                dependencyMapper.insert(row);
            } catch (Exception e) {
                log.warn("写入依赖关系失败：{}", e.getMessage());
            }
        }
    }

    /**
     * 写入慢查询记录（同一 trace + 语句幂等）。
     *
     * @param serviceName 服务名
     * @param rows        慢语句行（statement / latency / traceId）
     */
    public void saveSlowQueries(String serviceName, List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        String now = LocalDateTime.now().format(SEC);
        for (Map<String, Object> row : rows) {
            String statement = stringOf(row.get("statement"));
            String traceId = stringOf(row.get("traceId"));
            if (statement.isBlank()) {
                continue;
            }
            String id = hash(serviceName + "|" + traceId + "|" + statement);
            try {
                if (slowQueryMapper.selectById(id) != null) {
                    continue;
                }
                ObsSlowQueryDO entity = new ObsSlowQueryDO();
                entity.setId(id);
                entity.setServiceName(serviceName);
                entity.setStatement(statement.length() > 1000 ? statement.substring(0, 1000) : statement);
                entity.setLatency(longOf(row.get("latency")));
                entity.setTraceId(traceId);
                entity.setCollectedAt(now);
                slowQueryMapper.insert(entity);
            } catch (Exception e) {
                log.warn("写入慢查询失败：{}", e.getMessage());
            }
        }
    }

    /**
     * 计算 SHA-256 前 32 位十六进制摘要，作为稳定的业务主键。
     *
     * @param value 原始值
     * @return 32 位十六进制字符串
     */
    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                sb.append(String.format("%02x", bytes[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }

    /** 安全转字符串。 @param value 值 @return 字符串 */
    private String stringOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** 安全转 Double。 @param value 值 @return Double 或 null */
    private Double doubleOf(Object value) {
        return value instanceof Number n ? n.doubleValue() : null;
    }

    /** 安全转 Long。 @param value 值 @return Long 或 0 */
    private Long longOf(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
