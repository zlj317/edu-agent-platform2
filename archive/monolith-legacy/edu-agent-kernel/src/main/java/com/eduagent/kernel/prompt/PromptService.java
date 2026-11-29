package com.eduagent.kernel.prompt;

import com.eduagent.common.Ids;
import com.eduagent.spi.model.AuditRecord;
import com.eduagent.spi.port.AuditPort;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * Prompt 中心：模板、版本、灰度、A/B、Diff 与回滚（FR-25 ~ FR-27）。
 * <p>
 * 在平台中的位置：Agent 运行时的提示词来源。ChatService 通过 {@link #detail} 读取当前版本与
 * 灰度配置，按用户哈希决定使用主版本还是灰度版本；AgentService 用 {@link #options} 关联 Agent。
 * 依赖：{@link AuditPort} 记录发布 / 回滚 / 保存等变更，保证可追溯。
 * 关键规则：同一 Prompt 同一时刻只有一个 active 版本；灰度比例 &lt; 100 时目标版本为 gray，
 * 原 active 版本保持在线；回滚会把所有版本归档后重新激活目标版本。
 */
@Service
public class PromptService {

    /** 时间戳格式（仅精确到分钟，用于版本文档展示）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AuditPort auditPort;
    /** Prompt 模板列表：每个元素含版本链、灰度配置与运营指标（引用覆盖率、点踩率等）。 */
    private final List<Map<String, Object>> prompts = new ArrayList<>();

    /**
     * 构造 Prompt 中心。
     *
     * @param auditPort 审计端口，用于记录变更操作
     */
    public PromptService(AuditPort auditPort) {
        this.auditPort = auditPort;
    }

    /**
     * 启动时装载演示 Prompt 数据：5 个场景模板，每个含历史版本链与灰度配置。
     */
    @PostConstruct
    public void init() {
        // P-01 教学助理：核心提示词，含 v9~v13 版本链，v13 处于 20% 灰度
        prompt("P-01", "教学助理系统提示", "教学答疑", "周敏",
                "教学助理", "控制回答结构、引用编号与拒答边界，是教学场景的核心提示词。",
                "已发布", "v12", 93.5, 2.1, 2180, 0.874,
                List.of(
                        version("v9", "archived", "周敏", "2026-10-12 10:20", "初版结构：结论 + 步骤 + 引用", 0.812,
                                content("教学助理", "回答学生的课程与实训问题", "先给结论，再给步骤", 5, false)),
                        version("v10", "archived", "周敏", "2026-10-28 15:40", "增加术语表与安全提示", 0.836,
                                content("教学助理", "回答学生的课程与实训问题，涉及安全操作时必须先引用安全规范", "先给结论，再给步骤", 5, false)),
                        version("v11", "archived", "周敏", "2026-11-08 09:15", "引用校验更严格，禁止无依据回答", 0.858,
                                content("教学助理", "严格依据知识片段回答，禁止编造", "先给结论，再给步骤", 5, true)),
                        version("v12", "active", "周敏", "2026-11-18 14:30", "引用覆盖率提升至 93.5%，成为主版本", 0.874,
                                content("教学助理", "严格依据知识片段回答，禁止编造，知识不足时明确拒答并建议咨询渠道", "先给结论，再给步骤", 5, true)),
                        version("v13", "gray", "周敏", "2026-11-27 16:20", "增加鼓励性语言与学习建议，灰度 20%", 0.881,
                                content("教学助理", "严格依据知识片段回答，禁止编造，知识不足时明确拒答并建议咨询渠道", "先给结论，再给步骤", 6, true))
                ),
                of("grayVersion", "v13", "grayPercent", 20, "target", "按租户 + 用户哈希分流",
                        "winner", "v12", "autoRollback", true, "evalScore", 0.881));
        // P-02 仿真实训教练：强调“先读状态再操作”，写操作必须 HITL
        prompt("P-02", "仿真实训教练提示", "仿真实训", "陈立",
                "仿真实训教练", "先读设备状态再给操作指引，写操作必须请求人工确认。",
                "已发布", "v8", 88.6, 2.8, 2460, 0.842,
                List.of(
                        version("v7", "archived", "陈立", "2026-10-22 11:00", "设备状态读取与步骤指引", 0.801,
                                content("仿真实训教练", "根据设备实时状态给出下一步操作指引", "先读状态，再给步骤", 8, true)),
                        version("v8", "active", "陈立", "2026-11-20 09:30", "写操作 HITL 与安全回路提示", 0.842,
                                content("仿真实训教练", "根据设备实时状态给出下一步操作指引，写操作必须请求教师确认，禁止建议短接安全回路", "先读状态，再给步骤", 8, true))
                ),
                of("grayVersion", null, "grayPercent", 0, "target", "未开启灰度", "winner", "v8",
                        "autoRollback", true, "evalScore", 0.842));
        // P-03 出题评分：约束题型分布与 Rubric 逐项对齐
        prompt("P-03", "出题与评分 Rubric", "出题评分", "周敏",
                "出题评分官", "约束题型分布、难度配比与评分量表逐项对齐。",
                "已发布", "v6", 76.4, 4.6, 3120, 0.828,
                List.of(
                        version("v5", "archived", "周敏", "2026-10-30 10:00", "客观题生成模板", 0.790,
                                content("出题评分官", "按教学大纲生成试题并按 Rubric 评分", "先列评分项，再给分值与依据", 4, false)),
                        version("v6", "active", "周敏", "2026-11-21 17:10", "增加操作题与安全考点，评分逐项对齐", 0.828,
                                content("出题评分官", "按教学大纲生成试题并按 Rubric 逐项评分，操作题必须包含安全考点", "先列评分项，再给分值与依据", 4, false))
                ),
                of("grayVersion", "v7", "grayPercent", 10, "target", "按教师白名单分流", "winner", "v6",
                        "autoRollback", true, "evalScore", 0.828));
        // P-04 无引用拒答：检索为空或相似度不足时统一拒答，避免编造
        prompt("P-04", "无引用拒答模板", "安全合规", "周敏",
                "安全官", "检索为空或相似度不足时的统一拒答话术，避免编造。",
                "已发布", "v3", 96.8, 1.2, 680, 0.902,
                List.of(
                        version("v2", "archived", "周敏", "2026-10-18 13:20", "统一拒答话术", 0.876,
                                content("安全官", "检索为空时拒答并给出人工渠道", "直接说明无依据，给出替代路径", 3, true)),
                        version("v3", "active", "周敏", "2026-11-16 10:40", "区分无命中与低相似度两种拒答", 0.902,
                                content("安全官", "检索为空或相似度低于 0.35 时拒答，并给出人工渠道与安全提示", "直接说明无依据，给出替代路径", 3, true))
                ),
                of("grayVersion", null, "grayPercent", 0, "target", "未开启灰度", "winner", "v3",
                        "autoRollback", true, "evalScore", 0.902));
        // P-05 教务查询：强制组织权限过滤与敏感字段脱敏
        prompt("P-05", "教务数据查询提示", "教务管理", "沈舟",
                "教务助手", "自然语言转结构化查询，强制数据权限与敏感字段脱敏。",
                "已发布", "v4", 71.2, 3.4, 1740, 0.815,
                List.of(
                        version("v3", "archived", "沈舟", "2026-10-25 09:00", "考勤查询模板", 0.782,
                                content("教务助手", "将自然语言转换为教务查询并返回表格", "先确认口径，再给数据与图表", 4, false)),
                        version("v4", "active", "沈舟", "2026-11-19 11:25", "增加组织权限过滤与脱敏规则", 0.815,
                                content("教务助手", "将自然语言转换为教务查询并返回表格，数据必须按组织权限过滤，敏感字段脱敏", "先确认口径，再给数据与图表", 4, false))
                ),
                of("grayVersion", null, "grayPercent", 0, "target", "未开启灰度", "winner", "v4",
                        "autoRollback", true, "evalScore", 0.815));
    }

    /**
     * 生成一个版本的系统提示词正文，使用文本块统一结构（角色 / 任务 / 术语表 / 知识 / 输出要求 / 示例）。
     *
     * @param role        角色名，如“教学助理”
     * @param instruction 任务说明，决定回答口径与边界
     * @param format      输出格式要求，如“先给结论，再给步骤”
     * @param maxSteps    步骤数量上限，超过时模型应压缩步骤
     * @param refusal     是否启用“知识不足时拒答”的硬性条款
     * @return 渲染后的提示词字符串
     */
    private String content(String role, String instruction, String format, int maxSteps, boolean refusal) {
        return """
                你是一名 %s，服务于 {tenant_name} 的 {domain} 教学场景。

                ## 任务
                %s

                ## 领域术语表
                {glossary}

                ## 可用知识（必须以引用编号作答，禁止编造）
                {context_blocks}

                ## 输出要求
                1. %s；步骤不超过 %d 步
                2. 每个关键结论后必须标注引用编号 [n]
                3. 涉及安全操作时，先引用安全规范再给出步骤
                %s

                ## 示例
                问：伺服电机复位失败怎么办？
                答：结论……步骤……依据 [1][2]

                ## 本轮输入
                {question}
                """.formatted(role, instruction, format, maxSteps,
                refusal ? "4. 知识不足时明确说明并建议咨询渠道，禁止编造" : "4. 输出保持简洁，避免重复");
    }

    /**
     * 构造一个版本条目。
     *
     * @param version   版本号，如 {@code v12}
     * @param status    状态：archived / active / gray / draft
     * @param author    作者
     * @param createdAt 创建时间
     * @param note      版本变更说明
     * @param evalScore 该版本的评测得分（0~1）
     * @param content   提示词正文
     * @return 版本 Map；tokens 字段按版本号哈希模拟统计值
     */
    private Map<String, Object> version(String version, String status, String author, String createdAt,
                                        String note, double evalScore, String content) {
        return of("version", version, "status", status, "author", author, "createdAt", createdAt,
                "note", note, "evalScore", evalScore, "content", content,
                // 用版本号哈希模拟“该版本平均 Token 数”，范围约 620~800
                "tokens", 620 + version.hashCode() % 180);
    }

    /**
     * 追加一个 Prompt 模板。
     *
     * @param id               模板 ID
     * @param name             名称
     * @param scene            业务场景
     * @param owner            负责人
     * @param agentName        绑定的 Agent 名称
     * @param description      用途说明
     * @param status           模板状态（已发布 / 灰度中）
     * @param currentVersion   当前主版本
     * @param citationCoverage 引用覆盖率（%）
     * @param dislikeRate      点踩率（%）
     * @param avgTokens        平均 Token 消耗
     * @param evalScore        最新评测得分（0~1）
     * @param versions         版本链
     * @param gray             灰度配置
     */
    private void prompt(String id, String name, String scene, String owner, String agentName,
                        String description, String status, String currentVersion, double citationCoverage,
                        double dislikeRate, int avgTokens, double evalScore, List<Map<String, Object>> versions,
                        Map<String, Object> gray) {
        prompts.add(of("id", id, "name", name, "scene", scene, "owner", owner, "agentName", agentName,
                "description", description, "status", status, "currentVersion", currentVersion,
                "versions", versions,
                // 近 30 天调用量：用 ID 哈希模拟，范围约 12000~21000
                "usage30d", 12000 + Math.abs(id.hashCode() % 9000),
                "citationCoverage", citationCoverage, "dislikeRate", dislikeRate, "avgTokens", avgTokens,
                "evalScore", evalScore, "gray", gray, "updatedAt", "2026-11-27 16:20",
                // Nacos 配置键与热更新轮询间隔（秒）
                "nacosKey", "edu-agent/prompt/" + id.toLowerCase(), "hotReloadSeconds", 10));
    }

    /**
     * 列表视图：去掉体积较大的版本链，只给出当前版本、灰度与版本数量。
     *
     * @return 每个 Prompt 的概要信息
     */
    public List<Map<String, Object>> list() {
        return prompts.stream().map(p -> {
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.putAll(p);
            copy.remove("versions");
            copy.put("versionCount", ((List<?>) p.get("versions")).size());
            return copy;
        }).toList();
    }

    /**
     * 查询单个 Prompt 的完整详情（含版本链与灰度配置）。
     *
     * @param id Prompt ID
     * @return Prompt 完整 Map
     * @throws IllegalArgumentException Prompt 不存在时抛出
     */
    public Map<String, Object> detail(String id) {
        return find(id);
    }

    /**
     * 保存新草稿版本：在当前最新版本号上 +1，状态为 draft，不改变线上生效版本。
     *
     * @param id       Prompt ID
     * @param content  新版本正文；为 null 时沿用最新版本正文
     * @param note     变更说明；为 null 时使用默认说明
     * @param author   作者
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 新建的版本条目
     * @throws IllegalArgumentException Prompt 不存在时抛出
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> saveVersion(String id, String content, String note, String author,
                                           String tenantId, String actor) {
        Map<String, Object> prompt = find(id);
        List<Map<String, Object>> versions = (List<Map<String, Object>>) prompt.get("versions");
        // 版本号以链尾（最新保存）版本为基准递增
        Map<String, Object> latest = versions.get(versions.size() - 1);
        String latestVersion = String.valueOf(latest.get("version"));
        int next = Integer.parseInt(latestVersion.substring(1)) + 1;
        String version = "v" + next;
        Map<String, Object> created = version(version, "draft", author,
                LocalDateTime.now().format(TS), note == null ? "控制台保存草稿" : note, 0,
                content == null ? String.valueOf(latest.get("content")) : content);
        versions.add(created);
        prompt.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "PROMPT_SAVE",
                "prompt", id, "保存 Prompt 新版本 " + version, "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return created;
    }

    /**
     * 发布指定版本：根据灰度比例决定是“全量生效”还是“灰度分流”。
     *
     * @param id          Prompt ID
     * @param version     要发布的版本号
     * @param grayPercent 灰度比例（0~100）；&gt;=100 视为全量发布
     * @param target      灰度分流策略描述，可为 null
     * @param tenantId    租户 ID（审计用）
     * @param actor       操作人（审计用）
     * @return 更新后的 Prompt
     * @throws IllegalArgumentException Prompt 或版本不存在时抛出
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> publish(String id, String version, int grayPercent, String target,
                                       String tenantId, String actor) {
        Map<String, Object> prompt = find(id);
        List<Map<String, Object>> versions = (List<Map<String, Object>>) prompt.get("versions");
        Map<String, Object> targetVersion = versions.stream()
                .filter(v -> version.equals(v.get("version"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("版本不存在: " + version));
        // 状态流转第一步：把当前 active / gray 版本全部归档，保证同时只有一个生效版本
        for (Map<String, Object> v : versions) {
            String st = String.valueOf(v.get("status"));
            if ("active".equals(st) || "gray".equals(st)) {
                v.put("status", "archived");
            }
        }
        if (grayPercent >= 100) {
            // 全量发布：目标版本置为 active，清空灰度配置
            targetVersion.put("status", "active");
            prompt.put("currentVersion", version);
            prompt.put("status", "已发布");
            prompt.put("gray", of("grayVersion", null, "grayPercent", 0, "target", "全量发布",
                    "winner", version, "autoRollback", true, "evalScore", targetVersion.get("evalScore")));
        } else {
            // 灰度发布：目标版本置为 gray，保留 currentVersion 作为对照主版本
            targetVersion.put("status", "gray");
            prompt.put("status", "灰度中");
            prompt.put("gray", of("grayVersion", version, "grayPercent", grayPercent,
                    "target", target == null ? "按租户 + 用户哈希分流" : target, "winner", prompt.get("currentVersion"),
                    "autoRollback", true, "evalScore", targetVersion.get("evalScore")));
        }
        prompt.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "PROMPT_PUBLISH",
                "prompt", id, "发布 " + version + "，灰度 " + grayPercent + "%",
                "127.0.0.1", "成功", LocalDateTime.now().format(TS)));
        return prompt;
    }

    /**
     * 回滚到指定历史版本：所有版本先归档，再把目标版本置为 active。
     *
     * @param id       Prompt ID
     * @param version  回滚目标版本号
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 更新后的 Prompt
     * @throws IllegalArgumentException Prompt 或版本不存在时抛出
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> rollback(String id, String version, String tenantId, String actor) {
        Map<String, Object> prompt = find(id);
        List<Map<String, Object>> versions = (List<Map<String, Object>>) prompt.get("versions");
        Map<String, Object> target = versions.stream().filter(v -> version.equals(v.get("version"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("版本不存在: " + version));
        for (Map<String, Object> v : versions) {
            v.put("status", "archived");
        }
        target.put("status", "active");
        prompt.put("currentVersion", version);
        prompt.put("status", "已发布");
        prompt.put("gray", of("grayVersion", null, "grayPercent", 0, "target", "已回滚",
                "winner", version, "autoRollback", true, "evalScore", target.get("evalScore")));
        prompt.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "PROMPT_ROLLBACK",
                "prompt", id, "回滚至 " + version, "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return prompt;
    }

    /**
     * 计算两个版本的行级差异（基于最长公共子序列的逐行 diff）。
     *
     * @param id   Prompt ID
     * @param from 起始版本号
     * @param to   目标版本号
     * @return 行差异列表（type 为 same / add / del，含左右行号）、增删行数与评测分差
     * @throws IllegalArgumentException Prompt 或版本不存在时抛出
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> diff(String id, String from, String to) {
        Map<String, Object> prompt = find(id);
        List<Map<String, Object>> versions = (List<Map<String, Object>>) prompt.get("versions");
        Map<String, Object> a = versions.stream().filter(v -> from.equals(v.get("version"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("版本不存在: " + from));
        Map<String, Object> b = versions.stream().filter(v -> to.equals(v.get("version"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("版本不存在: " + to));
        // 按行切分；split(..., -1) 保留末尾空行，保证 diff 行号与原文一致
        List<String> left = List.of(String.valueOf(a.get("content")).split("\n", -1));
        List<String> right = List.of(String.valueOf(b.get("content")).split("\n", -1));
        // lcs[i][j] 表示 left[i..] 与 right[j..] 的最长公共子序列长度，从后向前填表
        int[][] lcs = new int[left.size() + 1][right.size() + 1];
        for (int i = left.size() - 1; i >= 0; i--) {
            for (int j = right.size() - 1; j >= 0; j--) {
                lcs[i][j] = left.get(i).equals(right.get(j))
                        ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        List<Map<String, Object>> lines = new ArrayList<>();
        int i = 0;
        int j = 0;
        int added = 0;
        int removed = 0;
        // 正向回溯 LCS：相同行标记 same；否则按剩余子序列长度决定标记 del 还是 add
        while (i < left.size() && j < right.size()) {
            if (left.get(i).equals(right.get(j))) {
                lines.add(diffLine("same", left.get(i), i + 1, j + 1));
                i++;
                j++;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                lines.add(diffLine("del", left.get(i), i + 1, null));
                removed++;
                i++;
            } else {
                lines.add(diffLine("add", right.get(j), null, j + 1));
                added++;
                j++;
            }
        }
        // 收尾：左侧剩余行全部为删除，右侧剩余行全部为新增
        while (i < left.size()) {
            lines.add(diffLine("del", left.get(i), i + 1, null));
            removed++;
            i++;
        }
        while (j < right.size()) {
            lines.add(diffLine("add", right.get(j), null, j + 1));
            added++;
            j++;
        }
        return of("promptId", id, "from", from, "to", to, "lines", lines,
                "summary", of("added", added, "removed", removed,
                        "evalDelta", Math.round((((Number) b.get("evalScore")).doubleValue()
                                - ((Number) a.get("evalScore")).doubleValue()) * 1000) / 1000.0));
    }

    /**
     * 构造一行 diff 结果。
     *
     * @param type    行类型：same / add / del
     * @param text    行文本
     * @param leftNo  原版本行号（新增行为 null）
     * @param rightNo 目标版本行号（删除行为 null）
     * @return diff 行 Map
     */
    private Map<String, Object> diffLine(String type, String text, Integer leftNo, Integer rightNo) {
        return of("type", type, "text", text, "leftNo", leftNo, "rightNo", rightNo);
    }

    /**
     * 按 ID 查找 Prompt，找不到时抛异常。
     *
     * @param id Prompt ID
     * @return Prompt Map
     * @throws IllegalArgumentException Prompt 不存在时抛出
     */
    private Map<String, Object> find(String id) {
        return prompts.stream().filter(p -> id.equals(p.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Prompt 不存在: " + id));
    }

    /**
     * 供下拉选择使用的精简选项。
     *
     * @return 含 id、名称、当前版本与场景的列表
     */
    public List<Map<String, Object>> options() {
        return prompts.stream().map(p -> of("id", p.get("id"), "name", p.get("name"),
                "currentVersion", p.get("currentVersion"), "scene", p.get("scene"))).toList();
    }
}
