package com.eduagent.module.govern.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SLO 管理器：基于真实成功率与延迟目标计算可用性、错误预算与燃烧率。
 *
 * <p>口径说明：</p>
 * <ul>
 *   <li>可用性目标 99.95%，允许错误率 0.05%；</li>
 *   <li>可用性 = (1 - agent-api 5 分钟错误率) × 100%；无流量时视为 100%（没有失败请求）；</li>
 *   <li>错误预算剩余 = 100 - 实际错误率 / 允许错误率 × 100，夹在 0~100；</li>
 *   <li>燃烧速率 = 实际错误率 / 允许错误率；无流量时为 0；</li>
 *   <li>TTFT P95 取模型网关 P95，目标 1200ms。</li>
 * </ul>
 */
@Component
public class SloManager {

    /** 可用性目标（百分比）。 */
    private static final double AVAILABILITY_TARGET = 99.95;

    /** TTFT P95 目标（毫秒）。 */
    private static final long TTFT_TARGET = 1200L;

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metricsRegistry;

    /**
     * 构造函数。
     *
     * @param metricsRegistry 运行时指标注册表
     */
    public SloManager(RuntimeMetricsRegistry metricsRegistry) {
        this.metricsRegistry = metricsRegistry;
    }

    /**
     * 计算 SLO 结果。
     *
     * @return availability / target / ttftP95 / ttftTarget / errorBudget / burnRate
     */
    public Map<String, Object> slo() {
        RuntimeMetricsRegistry.ComponentSnapshot api = metricsRegistry.snapshot("http.server");
        RuntimeMetricsRegistry.ComponentSnapshot model = metricsRegistry.snapshot("model-gateway");
        long calls = api.calls();
        long errors = api.errors();
        double actualErrorPercent = calls == 0 ? 0.0 : errors * 100.0 / calls;
        double allowedErrorPercent = 100.0 - AVAILABILITY_TARGET;
        double availability = calls == 0 ? 100.0 : (1.0 - errors * 1.0 / calls) * 100.0;
        double errorBudget = allowedErrorPercent <= 0 ? 100.0
                : clamp(100.0 - actualErrorPercent / allowedErrorPercent * 100.0, 0.0, 100.0);
        double burnRate = allowedErrorPercent <= 0 ? 0.0 : actualErrorPercent / allowedErrorPercent;

        Map<String, Object> slo = new LinkedHashMap<>();
        slo.put("availability", round2(availability));
        slo.put("target", AVAILABILITY_TARGET);
        slo.put("ttftP95", model.p95Millis());
        slo.put("ttftTarget", TTFT_TARGET);
        slo.put("errorBudget", round1(errorBudget));
        slo.put("burnRate", round1(burnRate));
        return slo;
    }

    /**
     * 当前可用性（百分比）。
     *
     * @return 可用性
     */
    public double availability() {
        return (double) slo().get("availability");
    }

    /**
     * 夹取工具。
     *
     * @param value 原始值
     * @param min   下限
     * @param max   上限
     * @return 夹取后的值
     */
    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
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
     * 保留一位小数。
     *
     * @param value 原始值
     * @return 一位小数
     */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
