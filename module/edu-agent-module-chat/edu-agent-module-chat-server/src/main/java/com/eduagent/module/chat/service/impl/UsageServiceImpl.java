package com.eduagent.module.chat.service.impl;

import com.eduagent.common.Ids;
import com.eduagent.module.chat.controller.admin.vo.UsageRecordRespVO;
import com.eduagent.module.chat.controller.admin.vo.UsageSummaryRespVO;
import com.eduagent.module.chat.convert.UsageConvert;
import com.eduagent.module.chat.dal.dataobject.UsageRecordDO;
import com.eduagent.module.chat.manager.UsageManager;
import com.eduagent.module.chat.service.UsageService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用量服务实现：基于 usage_record 真实记录写入与聚合。
 *
 * <p>金额统一以微元存储，展示时折算为元并保留两位小数；汇总窗口夹在 7~30 天，
 * 趋势按天补齐，缺失日期以 0 填充。</p>
 */
@Service
public class UsageServiceImpl implements UsageService {

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 日趋势展示格式。 */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");

    /** 用量管理器。 */
    private final UsageManager usageManager;

    /**
     * 构造函数，注入用量管理器。
     *
     * @param usageManager 用量管理器
     */
    public UsageServiceImpl(UsageManager usageManager) {
        this.usageManager = usageManager;
    }

    /**
     * 写入用量流水。
     *
     * @param tenantId         租户 ID
     * @param appId            应用 ID
     * @param model            模型 ID
     * @param promptTokens     输入 Token
     * @param completionTokens 输出 Token
     * @param costMicros       成本（微元）
     */
    @Override
    public void record(String tenantId, String appId, String model, long promptTokens,
                       long completionTokens, long costMicros) {
        UsageRecordDO record = new UsageRecordDO();
        record.setId(Ids.of("USE"));
        record.setTenantId(tenantId);
        record.setAppId(appId);
        record.setModel(model);
        record.setPromptTokens(promptTokens);
        record.setCompletionTokens(completionTokens);
        record.setCostMicros(costMicros);
        record.setCreatedAt(LocalDateTime.now().format(TS));
        usageManager.save(record);
    }

    /**
     * 汇总用量：总量、按模型 / 租户 / 日期聚合。
     *
     * @param tenantId 租户 ID，空表示全量
     * @param days     统计窗口天数
     * @return 汇总视图
     */
    @Override
    public UsageSummaryRespVO summary(String tenantId, int days) {
        int span = Math.max(7, Math.min(days, 30));
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        List<UsageRecordDO> scoped = allRecords(tenantId).stream()
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().compareTo(from.toString()) >= 0)
                .toList();

        long totalCost = scoped.stream().mapToLong(u -> u.getCostMicros() == null ? 0L : u.getCostMicros()).sum();
        long prompt = scoped.stream().mapToLong(u -> u.getPromptTokens() == null ? 0L : u.getPromptTokens()).sum();
        long completion = scoped.stream()
                .mapToLong(u -> u.getCompletionTokens() == null ? 0L : u.getCompletionTokens()).sum();
        long totalTokens = prompt + completion;
        long totalCalls = scoped.size();

        // 聚合容器：long[3] = {tokens, costMicros, calls}
        Map<String, long[]> byModel = new LinkedHashMap<>();
        Map<String, long[]> byTenant = new LinkedHashMap<>();
        Map<String, long[]> byDay = new LinkedHashMap<>();
        for (UsageRecordDO u : scoped) {
            long tokens = (u.getPromptTokens() == null ? 0L : u.getPromptTokens())
                    + (u.getCompletionTokens() == null ? 0L : u.getCompletionTokens());
            long cost = u.getCostMicros() == null ? 0L : u.getCostMicros();
            String model = u.getModel() == null ? "unknown" : u.getModel();
            long[] m = byModel.computeIfAbsent(model, k -> new long[3]);
            m[0] += tokens;
            m[1] += cost;
            m[2] += 1;
            String tid = u.getTenantId() == null ? "unknown" : u.getTenantId();
            long[] t = byTenant.computeIfAbsent(tid, k -> new long[3]);
            t[0] += tokens;
            t[1] += cost;
            t[2] += 1;
            String day = u.getCreatedAt().length() >= 10 ? u.getCreatedAt().substring(0, 10) : u.getCreatedAt();
            long[] d = byDay.computeIfAbsent(day, k -> new long[3]);
            d[0] += tokens;
            d[1] += cost;
            d[2] += 1;
        }

        final long totalCostFinal = totalCost;
        List<UsageSummaryRespVO.ModelUsage> models = byModel.entrySet().stream()
                .map(e -> new UsageSummaryRespVO.ModelUsage(e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[2], totalCostFinal == 0 ? 0.0
                                : Math.round(e.getValue()[1] * 1000.0 / totalCostFinal) / 10.0))
                .sorted((a, b) -> Long.compare(b.costMicros(), a.costMicros()))
                .toList();
        List<UsageSummaryRespVO.TenantUsage> tenants = byTenant.entrySet().stream()
                .map(e -> new UsageSummaryRespVO.TenantUsage(e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[2]))
                .sorted((a, b) -> Long.compare(b.costMicros(), a.costMicros()))
                .toList();
        List<UsageSummaryRespVO.DailyUsage> trend = new ArrayList<>();
        for (int i = span - 1; i >= 0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            long[] v = byDay.getOrDefault(date.toString(), new long[3]);
            trend.add(new UsageSummaryRespVO.DailyUsage(date.format(DAY),
                    Math.round(v[1] / 10000.0) / 100.0, v[0]));
        }
        return new UsageSummaryRespVO(totalCost, Math.round(totalCost / 10000.0) / 100.0, totalTokens,
                totalCalls, prompt, completion, models, tenants, trend);
    }

    /**
     * 查询用量明细。
     *
     * @param tenantId 租户 ID，空表示全量
     * @param model    模型 ID，空表示全量
     * @return 明细列表
     */
    @Override
    public List<UsageRecordRespVO> records(String tenantId, String model) {
        return allRecords(tenantId).stream()
                .filter(u -> model == null || model.isBlank() || model.equals(u.getModel()))
                .sorted(Comparator.comparing(UsageRecordDO::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(UsageConvert::toResp)
                .toList();
    }

    /**
     * 查询全部或指定租户的用量记录。
     *
     * @param tenantId 租户 ID，空表示全量
     * @return 用量记录
     */
    private List<UsageRecordDO> allRecords(String tenantId) {
        return usageManager.listByTenant(tenantId);
    }
}
