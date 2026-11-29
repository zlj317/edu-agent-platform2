package com.eduagent.module.govern.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduagent.common.PageResult;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.dal.dataobject.CostBudgetDO;
import com.eduagent.module.govern.manager.CostBudgetManager;
import com.eduagent.module.govern.manager.TenantManager;
import com.eduagent.module.govern.manager.UsageRecordManager;
import com.eduagent.module.govern.service.AuditService;
import com.eduagent.module.govern.service.CostService;
import com.eduagent.module.system.dal.dataobject.TenantDO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 成本服务实现：按 usage_record 真实聚合日/模型/租户/工具成本，并读取 cost_budget 预算。
 *
 * <p>金额统一从微元换算为元（保留两位小数）；成本占比按金额计算；预算优先匹配租户，
 * 缺失时回退平台级预算（tenant_id 为空）。</p>
 */
@Service
public class CostServiceImpl implements CostService {

    /** 日格式。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    /** 月格式。 */
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");
    /** 完整时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 用量记录管理器。 */
    private final UsageRecordManager usageRecordManager;
    /** 租户管理器。 */
    private final TenantManager tenantManager;
    /** 成本预算管理器。 */
    private final CostBudgetManager costBudgetManager;
    /** 审计服务。 */
    private final AuditService auditService;

    /**
     * 构造函数。
     *
     * @param usageRecordManager 用量记录管理器
     * @param tenantManager      租户管理器
     * @param costBudgetManager  成本预算管理器
     * @param auditService       审计服务
     */
    public CostServiceImpl(UsageRecordManager usageRecordManager, TenantManager tenantManager,
                           CostBudgetManager costBudgetManager, AuditService auditService) {
        this.usageRecordManager = usageRecordManager;
        this.tenantManager = tenantManager;
        this.costBudgetManager = costBudgetManager;
        this.auditService = auditService;
    }

    /**
     * 查询用量与成本汇总。
     *
     * @param tenantId 租户 ID
     * @param days     窗口天数
     * @return 汇总
     */
    @Override
    public Map<String, Object> summary(String tenantId, int days) {
        int span = Math.max(7, Math.min(days, 30));
        String month = LocalDate.now().format(MONTH);
        String fromDate = LocalDate.now().minusDays(span - 1L).toString();
        // 月度累计需覆盖整月，单独按月初起查，避免统计窗口小于当月已过天数时少算
        String monthStart = LocalDate.now().withDayOfMonth(1).toString();

        List<UsageRecordDO> records = usageRecordManager.listSince(tenantId, fromDate);
        List<UsageRecordDO> monthRecords = usageRecordManager.listSince(tenantId, monthStart);

        long totalTokens = records.stream().mapToLong(r -> nz(r.getPromptTokens()) + nz(r.getCompletionTokens())).sum();
        long promptTokens = records.stream().mapToLong(r -> nz(r.getPromptTokens())).sum();
        long completionTokens = records.stream().mapToLong(r -> nz(r.getCompletionTokens())).sum();
        long totalCostMicros = records.stream().mapToLong(r -> nz(r.getCostMicros())).sum();
        long monthCostMicros = monthRecords.stream().mapToLong(r -> nz(r.getCostMicros())).sum();

        Map<String, Object> budget = budget(tenantId, month, monthCostMicros);
        long monthTokens = monthRecords.stream().mapToLong(r -> nz(r.getPromptTokens()) + nz(r.getCompletionTokens())).sum();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCostMicros", totalCostMicros);
        result.put("totalCost", GovernConvert.microToYuan(totalCostMicros));
        result.put("totalTokens", totalTokens);
        result.put("promptTokens", promptTokens);
        result.put("completionTokens", completionTokens);
        result.put("totalCalls", records.size());
        result.put("monthCost", GovernConvert.microToYuan(monthCostMicros));
        result.put("monthTokens", monthTokens);
        result.put("budget", budget.get("budget"));
        result.put("budgetUsedPercent", budget.get("usedPercent"));
        result.put("byModel", byModel(records));
        result.put("byTenant", byTenant(records, tenantId));
        result.put("byTool", byTool(records));
        result.put("trend", trend(records, span));
        result.put("quota", quota());
        result.put("exportReady", true);
        result.put("generatedAt", LocalDateTime.now().format(TS));
        return result;
    }

    /**
     * 读取预算：优先租户预算，其次平台预算。
     *
     * @param tenantId 租户 ID
     * @param month    月份
     * @param used     已用成本（微元）
     * @return budget / usedPercent
     */
    private Map<String, Object> budget(String tenantId, String month, long used) {
        CostBudgetDO budget = costBudgetManager.resolveMonthlyBudget(tenantId, month);
        long budgetMicros = budget == null || budget.getBudgetMicros() == null ? 0L : budget.getBudgetMicros();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("budget", GovernConvert.microToYuan(budgetMicros));
        result.put("usedPercent", budgetMicros <= 0 ? 0.0
                : Math.round(used * 1000.0 / budgetMicros) / 10.0);
        return result;
    }

    /**
     * 按模型聚合今日成本。
     *
     * @param todayRecords 今日用量
     * @return 模型分布
     */
    private List<Map<String, Object>> byModel(List<UsageRecordDO> todayRecords) {
        Map<String, long[]> groups = new LinkedHashMap<>();
        for (UsageRecordDO record : todayRecords) {
            String model = record.getModel() == null ? "unknown" : record.getModel();
            long[] agg = groups.computeIfAbsent(model, k -> new long[3]);
            agg[0] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg[1] += nz(record.getCostMicros());
            agg[2]++;
        }
        long totalCost = groups.values().stream().mapToLong(v -> v[1]).sum();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : groups.entrySet()) {
            long[] agg = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("model", entry.getKey());
            row.put("name", GovernConvert.modelName(entry.getKey()));
            row.put("vendor", GovernConvert.modelVendor(entry.getKey()));
            row.put("tokens", agg[0]);
            row.put("costMicros", agg[1]);
            row.put("cost", GovernConvert.microToYuan(agg[1]));
            row.put("calls", agg[2]);
            row.put("share", totalCost == 0 ? 0.0 : Math.round(agg[1] * 1000.0 / totalCost) / 10.0);
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(((Number) b.get("costMicros")).longValue(),
                ((Number) a.get("costMicros")).longValue()));
        return rows;
    }

    /**
     * 按租户聚合今日成本。
     *
     * @param todayRecords 今日用量
     * @param monthRecords 本月用量
     * @param tenantId     当前租户
     * @return 租户分布
     */
    private List<Map<String, Object>> byTenant(List<UsageRecordDO> scopedRecords, String tenantId) {
        Map<String, long[]> groups = new LinkedHashMap<>();
        for (UsageRecordDO record : scopedRecords) {
            String key = record.getTenantId() == null ? "unknown" : record.getTenantId();
            long[] agg = groups.computeIfAbsent(key, k -> new long[3]);
            agg[0] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg[1] += nz(record.getCostMicros());
            agg[2]++;
        }
        Map<String, TenantDO> tenants = tenantManager.listAll().stream()
                .collect(Collectors.toMap(TenantDO::getId, t -> t, (a, b) -> a));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : groups.entrySet()) {
            TenantDO tenant = tenants.get(entry.getKey());
            long[] agg = entry.getValue();
            long quota = tenant == null || tenant.getTokenQuota() == null ? 0L : tenant.getTokenQuota();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("tenantId", entry.getKey());
            row.put("tenant", tenant == null ? entry.getKey() : tenant.getShortName());
            row.put("tokens", agg[0]);
            row.put("costMicros", agg[1]);
            row.put("cost", GovernConvert.microToYuan(agg[1]));
            row.put("calls", agg[2]);
            row.put("quota", quota);
            row.put("plan", tenant == null ? "-" : tenant.getPlan());
            row.put("usedPercent", quota <= 0 ? 0.0
                    : Math.round(agg[0] * 1000.0 / quota) / 10.0);
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(((Number) b.get("costMicros")).longValue(),
                ((Number) a.get("costMicros")).longValue()));
        return rows;
    }

    /**
     * 按工具聚合今日成本。
     *
     * @param todayRecords 今日用量
     * @return 工具分布
     */
    private List<Map<String, Object>> byTool(List<UsageRecordDO> todayRecords) {
        Map<String, long[]> groups = new LinkedHashMap<>();
        for (UsageRecordDO record : todayRecords) {
            if (record.getToolId() == null || record.getToolId().isBlank()) {
                continue;
            }
            long[] agg = groups.computeIfAbsent(record.getToolId(), k -> new long[3]);
            agg[0] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
            agg[1] += nz(record.getCostMicros());
            agg[2]++;
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : groups.entrySet()) {
            long[] agg = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("tool", entry.getKey());
            row.put("name", entry.getKey());
            row.put("category", "工具调用");
            row.put("calls", agg[2]);
            row.put("tokens", agg[0]);
            row.put("costMicros", agg[1]);
            row.put("cost", GovernConvert.microToYuan(agg[1]));
            rows.add(row);
        }
        rows.sort((a, b) -> Long.compare(((Number) b.get("calls")).longValue(),
                ((Number) a.get("calls")).longValue()));
        return rows;
    }

    /**
     * 按日聚合成本趋势。
     *
     * @param records 窗口内用量
     * @param span    天数
     * @return 趋势
     */
    private List<Map<String, Object>> trend(List<UsageRecordDO> records, int span) {
        Map<String, long[]> groups = new LinkedHashMap<>();
        for (int i = span - 1; i >= 0; i--) {
            groups.put(LocalDate.now().minusDays(i).toString(), new long[2]);
        }
        for (UsageRecordDO record : records) {
            String day = record.getCreatedAt() == null ? "" : record.getCreatedAt().substring(0, 10);
            long[] agg = groups.get(day);
            if (agg == null) {
                continue;
            }
            agg[0] += nz(record.getCostMicros());
            agg[1] += nz(record.getPromptTokens()) + nz(record.getCompletionTokens());
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        groups.forEach((day, agg) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", LocalDate.parse(day).format(DateTimeFormatter.ofPattern("MM-dd")));
            row.put("cost", GovernConvert.microToYuan(agg[0]));
            row.put("tokens", agg[1]);
            rows.add(row);
        });
        return rows;
    }

    /**
     * 构造租户配额列表。
     *
     * @param monthRecords 本月用量
     * @return 配额列表
     */
    private List<Map<String, Object>> quota() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (TenantDO tenant : tenantManager.listAll()) {
            long quota = tenant.getTokenQuota() == null ? 0L : tenant.getTokenQuota();
            long usedTokens = tenant.getTokenUsed() == null ? 0L : tenant.getTokenUsed();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("tenantId", tenant.getId());
            row.put("tenant", tenant.getShortName());
            row.put("dailyLimit", quota);
            row.put("used", usedTokens);
            row.put("percent", quota <= 0 ? 0.0 : Math.round(usedTokens * 1000.0 / quota) / 10.0);
            row.put("plan", tenant.getPlan());
            // system_tenant.monthly_budget 以元存储（与旧版租户接口一致），无需微元换算
            row.put("monthlyBudget", tenant.getMonthlyBudget() == null ? 0L : tenant.getMonthlyBudget());
            row.put("status", tenant.getStatus());
            rows.add(row);
        }
        return rows;
    }

    /**
     * 分页查询用量明细。
     *
     * @param page     页码
     * @param size     每页条数
     * @param tenantId 租户 ID
     * @param model    模型
     * @return 分页结果
     */
    @Override
    public PageResult<Map<String, Object>> records(int page, int size, String tenantId, String model) {
        int p = Math.max(1, page);
        int s = Math.max(1, Math.min(size, 100));
        Page<UsageRecordDO> resultPage = usageRecordManager.pageByTenantAndModel(p, s, tenantId, model);
        Map<String, TenantDO> tenants = tenantManager.listAll().stream()
                .collect(Collectors.toMap(TenantDO::getId, t -> t, (a, b) -> a));
        List<Map<String, Object>> views = resultPage.getRecords().stream().map(r -> {
            TenantDO tenant = tenants.get(r.getTenantId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", r.getId());
            row.put("tenantId", r.getTenantId());
            row.put("tenant", tenant == null ? r.getTenantId() : tenant.getShortName());
            row.put("model", r.getModel());
            row.put("modelName", GovernConvert.modelName(r.getModel()));
            row.put("appId", r.getAppId());
            row.put("toolId", r.getToolId());
            row.put("promptTokens", nz(r.getPromptTokens()));
            row.put("completionTokens", nz(r.getCompletionTokens()));
            row.put("tokens", nz(r.getPromptTokens()) + nz(r.getCompletionTokens()));
            row.put("costMicros", nz(r.getCostMicros()));
            row.put("cost", GovernConvert.microToYuan(nz(r.getCostMicros())));
            row.put("time", r.getCreatedAt());
            return row;
        }).toList();
        return PageResult.of(views, resultPage.getTotal(), p, s);
    }

    /**
     * 导出用量 CSV。
     *
     * @param tenantId 租户 ID
     * @return CSV
     */
    @Override
    public String exportCsv(String tenantId) {
        StringBuilder sb = new StringBuilder("时间,租户,模型,输入Token,输出Token,成本(元)\n");
        usageRecordManager.listByTenant(tenantId)
                .forEach(r -> sb.append(r.getCreatedAt()).append(',').append(r.getTenantId()).append(',')
                        .append(r.getModel()).append(',').append(nz(r.getPromptTokens())).append(',')
                        .append(nz(r.getCompletionTokens())).append(',')
                        .append(GovernConvert.microToYuan(nz(r.getCostMicros()))).append('\n'));
        return sb.toString();
    }

    /**
     * 更新租户日配额。
     *
     * @param tenantId   租户 ID
     * @param dailyLimit 日配额
     * @param actor      操作人
     * @return 更新结果
     */
    @Override
    public Map<String, Object> updateQuota(String tenantId, long dailyLimit, String actor) {
        TenantDO tenant = tenantManager.findById(tenantId);
        if (tenant == null) {
            throw new IllegalArgumentException("租户不存在: " + tenantId);
        }
        tenant.setTokenQuota(dailyLimit);
        tenantManager.update(tenant);
        auditService.record(tenantId, actor, "平台管理员", "COST_QUOTA_UPDATE", "system_tenant", tenantId,
                "更新日配额为 " + dailyLimit, "-", "成功");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tenantId", tenantId);
        result.put("dailyLimit", dailyLimit);
        result.put("updatedAt", LocalDateTime.now().format(TS));
        return result;
    }

    /**
     * 空值归零。
     *
     * @param value 值
     * @return 0 或原值
     */
    private long nz(Long value) {
        return value == null ? 0L : value;
    }
}
