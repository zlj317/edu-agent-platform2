package com.eduagent.framework.monitor;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 组件健康注册表：记录各依赖组件（MySQL、Redis、SkyWalking 等）的健康状态。
 *
 * <p>状态语义：</p>
 * <ul>
 *   <li>UP：组件可用；</li>
 *   <li>DEGRADED：组件可用但存在降级（如响应变慢、部分能力不可用）；</li>
 *   <li>DOWN：组件不可用。</li>
 * </ul>
 * <p>注册表本身不做探测，由各组件客户端在调用成功/失败时主动上报。</p>
 */
@Component
public class ComponentHealthRegistry {

    /** 组件名 -> 最近一次健康快照。 */
    private final Map<String, HealthSnapshot> states = new ConcurrentHashMap<>();

    /**
     * 组件健康状态枚举。
     */
    public enum HealthStatus {
        /** 可用。 */
        UP,
        /** 不可用。 */
        DOWN,
        /** 降级可用。 */
        DEGRADED
    }

    /**
     * 组件健康快照。
     *
     * @param component 组件名
     * @param status    健康状态
     * @param message   说明信息（为空时表示正常）
     * @param checkedAt 最近检查时间
     */
    public record HealthSnapshot(String component, HealthStatus status, String message, LocalDateTime checkedAt) {
    }

    /**
     * 上报组件健康状态。
     *
     * @param component 组件名
     * @param status    健康状态
     * @param message   说明信息，可为 null
     */
    public void mark(String component, HealthStatus status, String message) {
        if (component == null || component.isBlank()) {
            return;
        }
        states.put(component, new HealthSnapshot(component, status, message, LocalDateTime.now()));
    }

    /**
     * 标记组件可用。
     *
     * @param component 组件名
     */
    public void markUp(String component) {
        mark(component, HealthStatus.UP, null);
    }

    /**
     * 标记组件不可用。
     *
     * @param component 组件名
     * @param message   失败原因
     */
    public void markDown(String component, String message) {
        mark(component, HealthStatus.DOWN, message);
    }

    /**
     * 标记组件降级。
     *
     * @param component 组件名
     * @param message   降级原因
     */
    public void markDegraded(String component, String message) {
        mark(component, HealthStatus.DEGRADED, message);
    }

    /**
     * 查询指定组件的健康快照。
     *
     * @param component 组件名
     * @return 健康快照；组件从未上报时返回空 Optional
     */
    public Optional<HealthSnapshot> find(String component) {
        return Optional.ofNullable(states.get(component));
    }

    /**
     * 获取全部组件的健康快照。
     *
     * @return 组件名 -> 健康快照（按组件名排序）
     */
    public Map<String, HealthSnapshot> snapshot() {
        Map<String, HealthSnapshot> result = new LinkedHashMap<>();
        states.keySet().stream().sorted().forEach(name -> result.put(name, states.get(name)));
        return result;
    }
}
