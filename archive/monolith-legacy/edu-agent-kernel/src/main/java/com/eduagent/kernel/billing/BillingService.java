package com.eduagent.kernel.billing;

import com.eduagent.common.Ids;
import com.eduagent.common.PageResult;
import com.eduagent.kernel.catalog.PlatformCatalog;
import com.eduagent.spi.model.UsageRecord;
import com.eduagent.spi.port.UsagePort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.eduagent.common.Maps.of;

/**
 * 计量与成本：按租户 / 模型 / 工具 / 应用四维归因，配额与出账（FR-12 / FR-34 / FR-39）。
 * <p>
 * 在平台中的位置：财务与配额域，读侧使用 SPI 的 {@link UsagePort}（Chat 运行时写入用量），
 * 结合 {@link PlatformCatalog} 的模型价格与租户配额做聚合。Dashboard / 运营控制台展示本服务结果。
 * 关键规则：金额统一以“微元”存储（1 元 = 1,000,000 微元），展示时折算为元；
 * 预算按月计算，配额按日上限校验；CSV 导出不带金额分页。
 */
@Service
public class BillingService {

    /** 趋势图日期格式（MM-dd）。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    /** 完整时间戳格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 日期格式（用于按月前缀过滤）。 */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final UsagePort usage;
    private final PlatformCatalog catalog;

    /**
     * 构造计费服务。
     *
     * @param usage   用量端口
     * @param catalog 平台目录（模型价格、租户配额）
     */
    public BillingService(UsagePort usage, PlatformCatalog catalog) {
        this.usage = usage;
        this.catalog = catalog;
    }

    /**
     * 启动时生成近 14 天的演示用量数据（仅当用量表为空时执行）。
     * <p>数据规则：周末流量按 62% 折算；租户权重 0.46/0.27/0.14/0.13；
     * 首个模型 Qwen2.5-72B 的输入量放大 1.4 倍；输出 Token 约为输入的 32%~44%。
     */
    @PostConstruct
    public void seed() {
        if (!usage.listAll().isEmpty()) {
            return;
        }
        // 固定随机种子，保证每次启动生成相同的演示数据
        Random random = new Random(1128L);
        String[] models = {"qwen2.5-72b-instruct", "deepseek-v3", "gpt-4.1-mini", "qwen2.5-32b-instruct"};
        // 单价单位：元 / 千 Token
        double[] inputPrice = {0.004, 0.002, 0.003, 0.0015};
        double[] outputPrice = {0.012, 0.008, 0.011, 0.005};
        String[] tenants = {"T-1001", "T-1002", "T-1003", "T-1004"};
        double[] weights = {0.46, 0.27, 0.14, 0.13};
        // d=13..0 表示从 13 天前到今天
        for (int d = 13; d >= 0; d--) {
            LocalDate date = LocalDate.now().minusDays(d);
            boolean weekend = date.getDayOfWeek().getValue() >= 6;
            for (int t = 0; t < tenants.length; t++) {
                for (int m = 0; m < models.length; m++) {
                    // 流量因子 = 工作日/周末系数 × 租户权重 × 0~18% 的随机浮动
                    double factor = (weekend ? 0.62 : 1.0) * weights[t] * (1 + random.nextDouble() * 0.18);
                    long prompt = (long) (480000 * factor * (m == 0 ? 1.4 : 1));
                    long completion = (long) (prompt * (0.32 + random.nextDouble() * 0.12));
                    // 成本（微元）= 按千 Token 单价折算后乘以 1,000,000
                    long micros = Math.round((prompt / 1000.0 * inputPrice[m]
                            + completion / 1000.0 * outputPrice[m]) * 1_000_000);
                    usage.record(new UsageRecord(Ids.of("USE"), tenants[t], "app-" + t,
                            models[m], null, prompt, completion, Math.max(1, micros),
                            // 每条记录落在当天 9 点或更晚，按模型错开小时
                            date.atTime(9 + (m * 2), 10).format(TS)));
                }
            }
        }
    }

    /**
     * 用量与成本汇总：总量、按模型 / 租户 / 日期聚合、预算与配额。
     *
     * @param tenantId 租户 ID；为空表示全量
     * @param days     统计窗口天数，夹在 7~30 天
     * @return 汇总视图
     */
    public Map<String, Object> summary(String tenantId, int days) {
        List<UsageRecord> all = tenantId == null || tenantId.isBlank()
                ? usage.listAll() : usage.listByTenant(tenantId);
        int span = Math.max(7, Math.min(days, 30));
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        // 只保留窗口内的记录：createdAt 为 yyyy-MM-dd HH:mm:ss，可按日期前缀做字符串比较
        List<UsageRecord> scoped = all.stream()
                .filter(u -> u.createdAt() != null && u.createdAt().compareTo(from.format(DATE)) >= 0)
                .toList();

        long totalCost = scoped.stream().mapToLong(UsageRecord::costMicros).sum();
        long totalTokens = scoped.stream().mapToLong(u -> u.promptTokens() + u.completionTokens()).sum();
        long totalCalls = scoped.size();

        // 聚合容器：long[3] = {tokens, costMicros, calls}；按日聚合用 long[2] = {costMicros, tokens}
        Map<String, long[]> byModel = new LinkedHashMap<>();
        Map<String, long[]> byTenant = new LinkedHashMap<>();
        Map<String, long[]> byDay = new LinkedHashMap<>();
        for (UsageRecord u : scoped) {
            String model = u.model() == null ? "unknown" : u.model();
            long[] m = byModel.computeIfAbsent(model, k -> new long[3]);
            m[0] += u.promptTokens() + u.completionTokens();
            m[1] += u.costMicros();
            m[2] += 1;
            long[] t = byTenant.computeIfAbsent(u.tenantId(), k -> new long[3]);
            t[0] += u.promptTokens() + u.completionTokens();
            t[1] += u.costMicros();
            t[2] += 1;
            // 取时间戳前 10 位（yyyy-MM-dd）作为聚合键
            String day = u.createdAt().substring(0, 10);
            long[] dd = byDay.computeIfAbsent(day, k -> new long[2]);
            dd[0] += u.costMicros();
            dd[1] += u.promptTokens() + u.completionTokens();
        }

        // 按模型聚合视图：补充展示名、厂商与成本占比，再按成本降序
        List<Map<String, Object>> models = byModel.entrySet().stream().map(e -> {
            Map<String, Object> model = catalog.model(e.getKey()).orElse(Map.of());
            return of("model", e.getKey(), "name", model.getOrDefault("name", e.getKey()),
                    "vendor", model.getOrDefault("vendor", "-"),
                    "tokens", e.getValue()[0], "costMicros", e.getValue()[1],
                    "calls", e.getValue()[2],
                    "share", totalCost == 0 ? 0 : Math.round(e.getValue()[1] * 1000.0 / totalCost) / 10.0);
        }).sorted((a, b) -> Long.compare(((Number) b.get("costMicros")).longValue(),
                ((Number) a.get("costMicros")).longValue())).toList();

        // 按租户聚合视图：补充套餐、配额与已用百分比
        List<Map<String, Object>> tenants = byTenant.entrySet().stream().map(e -> {
            Map<String, Object> tenant = catalog.tenant(e.getKey()).orElse(Map.of());
            return of("tenantId", e.getKey(), "tenant", tenant.getOrDefault("shortName", e.getKey()),
                    "tokens", e.getValue()[0], "costMicros", e.getValue()[1], "calls", e.getValue()[2],
                    "plan", tenant.getOrDefault("plan", "-"),
                    "quota", tenant.getOrDefault("tokenQuota", 0L),
                    "usedPercent", quotaPercent(e.getValue()[0], (Long) tenant.getOrDefault("tokenQuota", 1L)));
        }).sorted((a, b) -> Long.compare(((Number) b.get("costMicros")).longValue(),
                ((Number) a.get("costMicros")).longValue())).toList();

        // 趋势补齐：窗口内每一天都输出一个点，缺失日期以 0 填充，保证折线连续
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = span - 1; i >= 0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            long[] v = byDay.getOrDefault(date.format(DateTimeFormatter.ISO_DATE), new long[2]);
            trend.add(of("date", date.format(DAY), "cost", Math.round(v[0] / 10000.0) / 100.0,
                    "tokens", v[1]));
        }

        // 月度预算（元）与本月累计成本（按 yyyy-MM 前缀过滤）
        long budget = 120_000;
        String monthPrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        long monthCost = all.stream().filter(u -> u.createdAt() != null
                        && u.createdAt().startsWith(monthPrefix))
                .mapToLong(UsageRecord::costMicros).sum();
        return of("totalCostMicros", totalCost, "totalCost", Math.round(totalCost / 10000.0) / 100.0,
                "totalTokens", totalTokens, "totalCalls", totalCalls,
                "promptTokens", scoped.stream().mapToLong(UsageRecord::promptTokens).sum(),
                "completionTokens", scoped.stream().mapToLong(UsageRecord::completionTokens).sum(),
                "monthCost", Math.round(monthCost / 10000.0) / 100.0, "budget", budget,
                "budgetUsedPercent", Math.round(monthCost / 1_000_000.0 * 100 / budget * 10) / 10.0,
                "byModel", models, "byTenant", tenants, "trend", trend,
                "byTool", toolsBreakdown(),
                "quota", catalog.tenants.stream().map(t -> of("tenantId", t.get("id"),
                        "tenant", t.get("shortName"), "dailyLimit", t.get("tokenQuota"),
                        "monthlyBudget", t.get("monthlyBudget"), "used", t.get("tokenUsed"),
                        "percent", quotaPercent(((Number) t.get("tokenUsed")).longValue(),
                                ((Number) t.get("tokenQuota")).longValue()),
                        "status", t.get("status"))).toList(),
                "exportReady", true);
    }

    /**
     * 按工具维度的成本拆分（演示为固定统计值）。
     *
     * @return 工具成本列表
     */
    private List<Map<String, Object>> toolsBreakdown() {
        return List.of(
                of("tool", "Agent 对话生成", "category", "模型", "calls", 48620, "costMicros", 68_420_000L),
                of("tool", "knowledge.search", "category", "检索", "calls", 24680, "costMicros", 8_640_000L),
                of("tool", "simulation.get_device_state", "category", "仿真", "calls", 12480, "costMicros", 3_260_000L),
                of("tool", "exam.grade_answer", "category", "评分", "calls", 540, "costMicros", 2_180_000L),
                of("tool", "academic.query_attendance", "category", "教务", "calls", 3820, "costMicros", 1_240_000L));
    }

    /**
     * 计算配额使用百分比（保留 1 位小数）。
     *
     * @param used  已用 Token
     * @param quota 配额 Token
     * @return 百分比；配额 &lt;= 0 时返回 0
     */
    private double quotaPercent(long used, long quota) {
        return quota <= 0 ? 0 : Math.round(used * 1000.0 / quota) / 10.0;
    }

    /**
     * 用量明细分页查询，支持按租户与模型过滤，按时间倒序。
     *
     * @param page     页码，从 1 开始
     * @param size     每页条数，最大 100
     * @param tenantId 租户 ID，空表示全部
     * @param model    模型 ID，空表示全部
     * @return 分页结果
     */
    public PageResult<Map<String, Object>> records(int page, int size, String tenantId, String model) {
        int p = Math.max(1, page);
        int s = Math.max(1, Math.min(size, 100));
        // 先过滤再排序，最后按 offset/limit 分页
        List<UsageRecord> all = usage.listAll().stream()
                .filter(u -> tenantId == null || tenantId.isBlank() || tenantId.equals(u.tenantId()))
                .filter(u -> model == null || model.isBlank() || model.equals(u.model()))
                .sorted(Comparator.comparing(UsageRecord::createdAt).reversed())
                .toList();
        List<Map<String, Object>> list = all.stream().skip((long) (p - 1) * s).limit(s)
                .map(u -> of("id", u.id(), "tenantId", u.tenantId(),
                        "tenant", catalog.tenant(u.tenantId()).map(t -> t.get("shortName")).orElse(u.tenantId()),
                        "appId", u.appId(), "model", u.model(),
                        "modelName", catalog.model(u.model()).map(m -> m.get("name")).orElse(u.model()),
                        "promptTokens", u.promptTokens(), "completionTokens", u.completionTokens(),
                        "tokens", u.promptTokens() + u.completionTokens(),
                        "costMicros", u.costMicros(), "cost", Math.round(u.costMicros() / 10000.0) / 100.0,
                        "createdAt", u.createdAt())).toList();
        return PageResult.of(list, all.size(), p, s);
    }

    /**
     * 导出用量明细 CSV。
     *
     * @param tenantId 租户 ID，空表示全部
     * @return CSV 文本
     */
    public String exportCsv(String tenantId) {
        // 表头固定，金额列按“元”保留两位
        StringBuilder sb = new StringBuilder("记录ID,租户,应用,模型,提示词Token,补全Token,成本(元),时间\n");
        usage.listAll().stream()
                .filter(u -> tenantId == null || tenantId.isBlank() || tenantId.equals(u.tenantId()))
                .forEach(u -> sb.append(u.id()).append(',').append(u.tenantId()).append(',')
                        .append(u.appId()).append(',').append(u.model()).append(',')
                        .append(u.promptTokens()).append(',').append(u.completionTokens()).append(',')
                        .append(Math.round(u.costMicros() / 10000.0) / 100.0).append(',')
                        .append(u.createdAt()).append('\n'));
        return sb.toString();
    }

    /**
     * 更新租户的日 Token 配额。
     *
     * @param tenantId   租户 ID
     * @param dailyLimit 新的日配额（Token）
     * @param actor      操作人
     * @return 更新结果
     * @throws IllegalArgumentException 租户不存在时抛出
     */
    public Map<String, Object> updateQuota(String tenantId, long dailyLimit, String actor) {
        Map<String, Object> tenant = catalog.tenant(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("租户不存在: " + tenantId));
        tenant.put("tokenQuota", dailyLimit);
        return of("tenantId", tenantId, "tokenQuota", dailyLimit, "updatedAt", LocalDateTime.now().format(TS));
    }
}
