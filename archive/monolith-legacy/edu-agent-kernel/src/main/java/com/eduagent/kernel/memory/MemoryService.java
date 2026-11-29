package com.eduagent.kernel.memory;

import com.eduagent.common.Ids;
import com.eduagent.spi.core.MemoryStore;
import com.eduagent.spi.model.MemoryItem;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.eduagent.common.Maps.of;

/**
 * 三层记忆：工作记忆（会话窗口）、情景记忆（任务轨迹）、长期记忆（稳定画像）。
 * 写入包含置信度过滤、语义去重与冲突消解（FR-24）。
 * <p>
 * 在平台中的位置：Agent 运行时的记忆组件，实现 SPI 的 {@link MemoryStore}。
 * ChatService 在规划前 {@link #recall} 召回、在会话结束时 {@link #write} 写入情景记忆；
 * 控制台通过 {@link #listAll} / {@link #conflicts} 查看与处理冲突条目。
 * 关键规则：置信度低于 0.6 的记忆直接丢弃；同 key 的长期记忆内容冲突时，旧条目标记 ARCHIVED、
 * 新条目标记 CONFLICTED，等待人工在 {@link #resolve} 中确认保留哪一条。
 */
@Service
public class MemoryService implements MemoryStore {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 记忆条目存储：写时复制列表，读多写少且需要遍历时安全。 */
    private final List<MemoryItem> items = new CopyOnWriteArrayList<>();

    /**
     * 启动时装载演示记忆：同一学员 U-1001 覆盖三层记忆，并预置一条冲突记录便于演示。
     */
    @PostConstruct
    public void init() {
        String now = LocalDateTime.now().format(TS);
        // 长期记忆：稳定画像（学习偏好、薄弱点、课程、目标）
        items.add(new MemoryItem("MEM-001", "T-1001", "U-1001", "长期记忆", "学习偏好",
                "偏好步骤化讲解，先给结论再列操作步骤，配合示意图理解。", 0.94, "ACTIVE",
                now, "2027-05-28", 18));
        items.add(new MemoryItem("MEM-002", "T-1001", "U-1001", "长期记忆", "薄弱知识点",
                "伺服电机编码器信号与屏蔽接地容易混淆，需要结合故障码强化练习。", 0.89, "ACTIVE",
                now, "2027-05-28", 12));
        items.add(new MemoryItem("MEM-003", "T-1001", "U-1001", "长期记忆", "课程",
                "本学期主修《机电一体化实训》，任课教师陈立，每周四下午 2 节。", 0.98, "ACTIVE",
                now, "2027-01-20", 26));
        items.add(new MemoryItem("MEM-004", "T-1001", "U-1001", "长期记忆", "学习目标",
                "计划在本学期通过中级电工证考试，重点关注电气安全与 PLC 调试。", 0.84, "ACTIVE",
                now, "2027-02-01", 9));
        // 情景记忆：带时间衰减的近期任务轨迹
        items.add(new MemoryItem("MEM-005", "T-1001", "U-1001", "情景记忆", "上次实验",
                "实验四：伺服电机复位连续三次失败，最终定位为编码器电缆屏蔽层破损。", 0.92, "ACTIVE",
                LocalDateTime.now().minusDays(2).format(TS), "2026-12-28", 5));
        items.add(new MemoryItem("MEM-006", "T-1001", "U-1001", "情景记忆", "上次咨询",
                "咨询数控机床对刀与刀补输入，Agent 提供了 SOP 与演示视频链接。", 0.87, "ACTIVE",
                LocalDateTime.now().minusDays(5).format(TS), "2026-12-23", 3));
        // 工作记忆：当前会话上下文，新鲜度权重最高
        items.add(new MemoryItem("MEM-007", "T-1001", "U-1001", "工作记忆", "当前会话",
                "本轮聚焦 AL.32 过载报警的排查与复位操作。", 0.76, "ACTIVE",
                LocalDateTime.now().format(TS), "2026-11-29", 1));
        // 冲突示例：旧班级记录与教务系统不一致，状态为 CONFLICTED
        items.add(new MemoryItem("MEM-008", "T-1001", "U-1001", "长期记忆", "班级",
                "机电 2302（旧记录），与当前教务系统班级机电 2301 冲突，待确认。", 0.68, "CONFLICTED",
                LocalDateTime.now().minusDays(9).format(TS), "2027-05-28", 2));
        // 教师用户 U-1002 的记忆，用于演示按用户隔离
        items.add(new MemoryItem("MEM-009", "T-1001", "U-1002", "长期记忆", "教学偏好",
                "出题时偏好中等难度、包含安全操作考点的题目。", 0.91, "ACTIVE",
                now, "2027-05-28", 14));
        items.add(new MemoryItem("MEM-010", "T-1001", "U-1002", "情景记忆", "上次批改",
                "批改机电 2301 实训报告 46 份，平均分 82.4，集中问题为数据分析不充分。", 0.88, "ACTIVE",
                LocalDateTime.now().minusDays(1).format(TS), "2026-12-27", 6));
    }

    /**
     * 召回与查询相关的记忆，按综合得分降序取前 limit 条。
     *
     * @param tenantId 租户 ID，用于隔离
     * @param userId   用户 ID，用于隔离
     * @param query    查询文本，用于计算语义相关度
     * @param type     记忆类型过滤；为空表示不过滤
     * @param limit    返回条数上限，&lt;=0 时默认 6 条
     * @return 按得分降序排列的记忆条目
     */
    @Override
    public List<MemoryItem> recall(String tenantId, String userId, String query, String type, int limit) {
        return items.stream()
                .filter(m -> tenantId.equals(m.tenantId()) && userId.equals(m.userId()))
                // 已归档（失效）的记忆不参与召回
                .filter(m -> !"ARCHIVED".equals(m.status()))
                .filter(m -> type == null || type.isBlank() || type.equals(m.type()))
                .map(m -> new Scored(m, score(m, query)))
                .sorted(Comparator.comparingDouble(Scored::value).reversed())
                .limit(limit <= 0 ? 6 : limit)
                .map(Scored::item)
                .toList();
    }

    /**
     * 计算单条记忆的综合得分。
     * <p>权重：语义相关 0.5 + 新鲜度 0.15 + 置信度 0.25 + 使用频次 0.1。
     *
     * @param m     记忆条目
     * @param query 查询文本，可为空
     * @return 0~1 的得分
     */
    private double score(MemoryItem m, String query) {
        // 语义相关度：按查询与记忆内容的二元组覆盖率估算，乘以 1.6 放大后截断到 1.0
        double semantic = 0.5;
        if (query != null && !query.isBlank()) {
            Set<String> q = grams(query);
            Set<String> c = grams(m.content() + m.key());
            long hit = q.stream().filter(c::contains).count();
            semantic = q.isEmpty() ? 0.5 : Math.min(1.0, (double) hit / q.size() * 1.6);
        }
        // 新鲜度：工作记忆 1.0 > 情景记忆 0.72 > 长期记忆 0.55
        double freshness = m.type().equals("工作记忆") ? 1.0 : m.type().equals("情景记忆") ? 0.72 : 0.55;
        double importance = m.confidence();
        // 使用频次：20 次使用达到饱和
        double usage = Math.min(1.0, m.useCount() / 20.0);
        return semantic * 0.5 + freshness * 0.15 + importance * 0.25 + usage * 0.1;
    }

    /**
     * 将文本切分为二元组集合，用于轻量语义匹配（先去掉常见标点）。
     *
     * @param text 输入文本
     * @return 相邻两字组成的集合
     */
    private Set<String> grams(String text) {
        Set<String> set = new LinkedHashSet<>();
        String t = text.replaceAll("[\\s，。；：、,.!?]", "");
        for (int i = 0; i < t.length() - 1; i++) {
            set.add(t.substring(i, i + 2));
        }
        return set;
    }

    /**
     * 写入一条记忆，包含置信度过滤、去重与冲突消解。
     *
     * @param item 待写入的记忆
     */
    @Override
    public void write(MemoryItem item) {
        // 置信度过低的记忆不进入存储，避免污染画像
        if (item.confidence() < 0.6) {
            return;
        }
        // 查找同用户、同 key、同属长期记忆且未归档的旧条目
        MemoryItem sameKey = items.stream()
                .filter(m -> m.userId().equals(item.userId()) && m.key().equals(item.key())
                        && "长期记忆".equals(m.type()) && !"ARCHIVED".equals(m.status()))
                .findFirst().orElse(null);
        if (sameKey != null) {
            // 内容完全一致：视为重复写入，直接忽略
            if (sameKey.content().equals(item.content())) {
                return;
            }
            // 内容冲突：旧条目归档保留痕迹，新条目以 CONFLICTED 状态入队等待人工确认
            items.remove(sameKey);
            items.add(sameKey.withStatus("ARCHIVED"));
            items.add(new MemoryItem(item.id(), item.tenantId(), item.userId(), item.type(), item.key(),
                    item.content(), item.confidence(), "CONFLICTED", item.createdAt(), item.expiresAt(), 0));
            return;
        }
        items.add(item);
    }

    /**
     * 新增一条记忆（默认 180 天有效期），并走统一的写入校验流程。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param type       记忆类型；为空时默认“长期记忆”
     * @param key        记忆键（同类覆盖判定的依据）
     * @param content    记忆内容
     * @param confidence 置信度（0~1）
     * @return 构造出的记忆条目（可能因校验未真正入库）
     */
    public MemoryItem add(String tenantId, String userId, String type, String key, String content, double confidence) {
        MemoryItem item = new MemoryItem(Ids.of("MEM"), tenantId, userId,
                type == null ? "长期记忆" : type, key, content, confidence, "ACTIVE",
                LocalDateTime.now().format(TS), LocalDateTime.now().plusDays(180)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd")), 0);
        write(item);
        return item;
    }

    /**
     * 列出某用户的全部记忆（按创建时间倒序）。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 记忆列表
     */
    @Override
    public List<MemoryItem> list(String tenantId, String userId) {
        return items.stream()
                .filter(m -> tenantId.equals(m.tenantId()) && userId.equals(m.userId()))
                .sorted(Comparator.comparing(MemoryItem::createdAt).reversed())
                .toList();
    }

    /**
     * 列出某租户下所有用户的记忆（控制台用）。
     *
     * @param tenantId 租户 ID
     * @return 记忆列表，按创建时间倒序
     */
    public List<MemoryItem> listAll(String tenantId) {
        return items.stream().filter(m -> tenantId.equals(m.tenantId()))
                .sorted(Comparator.comparing(MemoryItem::createdAt).reversed()).toList();
    }

    /**
     * 按记忆 ID 查找。
     *
     * @param id 记忆 ID
     * @return 命中返回记忆条目，否则返回 null
     */
    @Override
    public MemoryItem findById(String id) {
        return items.stream().filter(m -> id.equals(m.id())).findFirst().orElse(null);
    }

    /**
     * 物理删除一条记忆（用于用户行使“删除记忆”权利）。
     *
     * @param id 记忆 ID
     */
    @Override
    public void delete(String id) {
        items.removeIf(m -> id.equals(m.id()));
    }

    /**
     * 处理冲突记忆：保留则置为 ACTIVE，否则置为 ARCHIVED。
     *
     * @param id     记忆 ID
     * @param action 处置动作，{@code keep} 表示保留，其余值视为归档
     * @return 处置后的记忆条目；ID 不存在时返回 null
     */
    public MemoryItem resolve(String id, String action) {
        MemoryItem item = findById(id);
        if (item == null) {
            return null;
        }
        items.remove(item);
        MemoryItem resolved = item.withStatus("keep".equals(action) ? "ACTIVE" : "ARCHIVED");
        items.add(resolved);
        return resolved;
    }

    /**
     * 列出某租户下处于冲突状态的记忆，等待人工确认。
     *
     * @param tenantId 租户 ID
     * @return 冲突记忆列表
     */
    public List<MemoryItem> conflicts(String tenantId) {
        return items.stream().filter(m -> tenantId.equals(m.tenantId()) && "CONFLICTED".equals(m.status()))
                .toList();
    }

    /**
     * 返回全部记忆的副本（统计与调试用）。
     *
     * @return 记忆条目副本
     */
    public List<MemoryItem> all() {
        return new ArrayList<>(items);
    }

    /**
     * 带得分的记忆包装，用于排序。
     *
     * @param item  记忆条目
     * @param value 综合得分
     */
    private record Scored(MemoryItem item, double value) {
    }
}
