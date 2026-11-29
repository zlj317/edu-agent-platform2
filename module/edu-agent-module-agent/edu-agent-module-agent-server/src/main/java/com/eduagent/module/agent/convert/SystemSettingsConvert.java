package com.eduagent.module.agent.convert;

import com.eduagent.module.agent.controller.admin.vo.ApiKeyRespVO;
import com.eduagent.module.agent.controller.admin.vo.RoutingRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigRespVO;
import com.eduagent.module.agent.dal.dataobject.PlatformModelDO;
import com.eduagent.module.agent.dal.dataobject.SystemApiKeyDO;
import com.eduagent.module.agent.dal.dataobject.SystemConfigDO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 系统设置转换器：把配置、密钥、路由相关的 DO 转换为前端视图。
 */
public final class SystemSettingsConvert {

    /** 时间展示格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 健康状态取值：仅健康模型具备故障转移资格。 */
    private static final String STATUS_HEALTHY = "健康";

    /** 纯静态工具类，禁止实例化。 */
    private SystemSettingsConvert() {
    }

    /**
     * 配置 DO → 视图。
     *
     * @param config 配置 DO
     * @return 配置视图
     */
    public static SystemConfigRespVO toConfigResp(SystemConfigDO config) {
        return new SystemConfigRespVO(config.getConfigKey(), config.getDescription(), config.getType(),
                config.getConfigValue(), config.getEnv(), config.getUpdatedAt());
    }

    /**
     * 模型 DO → 路由视图。
     *
     * <p>故障转移资格 = 已启用且健康状态为“健康”，与模型网关的降级选路口径一致。</p>
     *
     * @param model 模型 DO
     * @return 路由视图
     */
    public static RoutingRespVO toRoutingResp(PlatformModelDO model) {
        boolean enabled = Boolean.TRUE.equals(model.getEnabled());
        boolean failover = enabled && STATUS_HEALTHY.equals(model.getStatus());
        return new RoutingRespVO(model.getId(), model.getName(), model.getWeight(), model.getLatencyP95(),
                model.getErrorRate(), enabled, failover);
    }

    /**
     * 密钥 DO → 视图。
     *
     * @param apiKey 密钥 DO
     * @param scopes 已解析的授权范围
     * @return 密钥视图
     */
    public static ApiKeyRespVO toApiKeyResp(SystemApiKeyDO apiKey, List<String> scopes) {
        return new ApiKeyRespVO(apiKey.getId(), apiKey.getName(), apiKey.getPrefix(), scopes,
                apiKey.getCalls30d() == null ? 0L : apiKey.getCalls30d(), apiKey.getLastUsedAt(),
                format(apiKey.getCreateTime()), apiKey.getStatus());
    }

    /**
     * 格式化时间；为空时返回占位符。
     *
     * @param time 时间
     * @return yyyy-MM-dd HH:mm 字符串，空值返回 "-"
     */
    public static String format(LocalDateTime time) {
        return time == null ? "-" : time.format(TS);
    }
}
