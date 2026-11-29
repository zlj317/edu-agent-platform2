package com.eduagent.module.system.service.impl;

import com.eduagent.module.system.controller.admin.vo.MenuRespVO;
import com.eduagent.module.system.controller.admin.vo.RoleRespVO;
import com.eduagent.module.system.controller.admin.vo.TenantRespVO;
import com.eduagent.module.system.controller.admin.vo.UserRespVO;
import com.eduagent.module.system.convert.MenuConvert;
import com.eduagent.module.system.convert.UserConvert;
import com.eduagent.module.system.dal.dataobject.RoleDO;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import com.eduagent.module.system.manager.AuthManager;
import com.eduagent.module.system.service.SystemService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 系统管理服务实现：租户、用户、角色、菜单均从 MySQL 读取，并组装平台总览。
 */
@Service
public class SystemServiceImpl implements SystemService {

    /** Agent 数量：本阶段 Agent 模块尚未迁移，沿用旧版演示目录规模。 */
    private static final int AGENT_COUNT = 6;

    /** 模型数量：本阶段沿用旧版演示目录规模。 */
    private static final int MODEL_COUNT = 6;

    /** 工具数量：本阶段沿用旧版演示口径。 */
    private static final int TOOL_COUNT = 24;

    /** 系统数据管理器。 */
    private final AuthManager authManager;

    /**
     * 构造函数，注入系统数据管理器。
     *
     * @param authManager 系统数据管理器
     */
    public SystemServiceImpl(AuthManager authManager) {
        this.authManager = authManager;
    }

    /**
     * 查询租户列表，并补充用量百分比、用户数与 Agent 数量。
     *
     * @return 租户视图列表
     */
    @Override
    public List<TenantRespVO> listTenants() {
        // 一次性统计各租户用户数，避免循环查库
        Map<String, Long> userCounts = authManager.countUsersByTenant();
        return authManager.findTenants().stream()
                .map(tenant -> toTenantResp(tenant, userCounts.getOrDefault(tenant.getId(), 0L)))
                .toList();
    }

    /**
     * 查询用户列表（脱敏）。
     *
     * @return 用户视图列表
     */
    @Override
    public List<UserRespVO> listUsers() {
        return authManager.findUsers().stream().map(UserConvert::toListItem).toList();
    }

    /**
     * 查询角色列表。
     *
     * @return 角色视图列表
     */
    @Override
    public List<RoleRespVO> listRoles() {
        return authManager.findRoles().stream()
                .map(role -> new RoleRespVO(role.getId(), role.getCode(), role.getName(), role.getDescription()))
                .toList();
    }

    /**
     * 查询全量菜单。
     *
     * @return 菜单视图列表
     */
    @Override
    public List<MenuRespVO> listMenus() {
        return MenuConvert.toRespList(authManager.findMenus());
    }

    /**
     * 查询平台总览：规模统计、环境列表、双库兼容、安全与授权信息。
     *
     * @return 平台总览数据
     */
    @Override
    public Map<String, Object> overview() {
        List<Map<String, Object>> envs = new ArrayList<>();
        // 生成 dev / test / pre / prod 四个环境的运行时信息（prod 实例数更多）
        for (String env : List.of("dev", "test", "pre", "prod")) {
            envs.add(of("env", env, "status", "prod".equals(env) ? "运行中" : "正常",
                    "version", "1.0.0", "instances", "prod".equals(env) ? 26 : 8,
                    "updatedAt", "2026-11-28 09:00"));
        }
        return of("tenants", authManager.findTenants().size(),
                "users", authManager.findUsers().size(),
                "agents", AGENT_COUNT, "models", MODEL_COUNT, "tools", TOOL_COUNT, "envs", envs,
                // 双库兼容矩阵：MySQL 主库与达梦 DM8 双库并行
                "dialects", list(of("name", "MySQL 9.7.2 LTS", "status", "主库", "compatibility", "100%"),
                        of("name", "达梦 DM8 8.1.x", "status", "双库并行", "compatibility", "100%")),
                // 安全基线：等保三级、审计保留 180 天、PII 脱敏、密钥托管与轮换 30 天
                "security", of("level", "等保三级", "auditRetentionDays", 180,
                        "piiMasking", true, "keyVault", "Vault", "rotationDays", 30),
                // 授权信息：企业版，2027-08-31 到期，最多 500 租户、150 万用户
                "license", of("plan", "企业版", "expireAt", "2027-08-31", "maxTenants", 500,
                        "maxUsers", 1_500_000));
    }

    /**
     * 把租户 DO 转换为视图，并计算用量百分比与用户数。
     *
     * @param tenant    租户 DO
     * @param userCount 租户下用户数
     * @return 租户视图
     */
    private TenantRespVO toTenantResp(TenantDO tenant, long userCount) {
        long used = tenant.getTokenUsed() == null ? 0L : tenant.getTokenUsed();
        long quota = tenant.getTokenQuota() == null ? 0L : tenant.getTokenQuota();
        // 用量百分比保留一位小数，配额为 0 时按 0 处理，避免除零
        double usedPercent = quota == 0 ? 0.0 : Math.round(used * 1000.0 / quota) / 10.0;
        return new TenantRespVO(tenant.getId(), tenant.getName(), tenant.getShortName(), tenant.getPlan(),
                splitOrgs(tenant.getOrgs()), tenant.getStudents(), tenant.getTeachers(),
                tenant.getTokenQuota(), tenant.getTokenUsed(), tenant.getMonthlyBudget(),
                tenant.getMonthlyCost(), tenant.getStatus(), tenant.getExpireAt(), tenant.getContact(),
                tenant.getCreatedAt(), usedPercent, userCount, AGENT_COUNT);
    }

    /**
     * 把英文逗号分隔的组织字符串拆分为列表。
     *
     * @param orgs 组织字符串
     * @return 组织列表；为空时返回空列表
     */
    private List<String> splitOrgs(String orgs) {
        if (orgs == null || orgs.isBlank()) {
            return List.of();
        }
        return Arrays.stream(orgs.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }
}
