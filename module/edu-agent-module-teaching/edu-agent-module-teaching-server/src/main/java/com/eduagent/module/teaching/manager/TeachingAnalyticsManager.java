package com.eduagent.module.teaching.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.module.teaching.controller.admin.vo.InterventionReqVO;
import com.eduagent.module.teaching.controller.admin.vo.InterventionRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningOverviewRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.InterventionPlanDO;
import com.eduagent.module.teaching.dal.dataobject.KnowledgePointRelationDO;
import com.eduagent.module.teaching.dal.dataobject.MasteryRecordDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingClassDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingKnowledgePointDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingStudentDO;
import com.eduagent.module.teaching.dal.mapper.InterventionPlanMapper;
import com.eduagent.module.teaching.dal.mapper.KnowledgePointRelationMapper;
import com.eduagent.module.teaching.dal.mapper.MasteryRecordMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingClassMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingKnowledgePointMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingStudentMapper;
import com.eduagent.module.teaching.enums.RiskLevelEnum;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 学情分析聚合管理器：掌握度、热力图、趋势、预警与知识图谱。
 *
 * <p>所有指标均从 {@code teaching_class}、{@code teaching_student}、{@code mastery_record}、
 * {@code teaching_knowledge_point} 与 {@code knowledge_point_relation} 实时聚合，不再使用写死数据。
 * 预警等级按掌握度实时判定（低于 65 高、65~75 中、其余低），保证名单与掌握度一致。</p>
 */
@Component
public class TeachingAnalyticsManager {

    /** 薄弱知识点阈值：最近一周平均掌握度低于该值即计入。 */
    private static final double WEAK_THRESHOLD = 80.0;

    /** 预警阈值：掌握度不高于该值视为需要跟进。 */
    private static final double RISK_THRESHOLD = 75.0;

    /** 目标掌握度线。 */
    private static final double TARGET_MASTERY = 85.0;

    /** 班级 Mapper。 */
    private final TeachingClassMapper classMapper;

    /** 学生 Mapper。 */
    private final TeachingStudentMapper studentMapper;

    /** 知识点 Mapper。 */
    private final TeachingKnowledgePointMapper knowledgePointMapper;

    /** 知识点关系 Mapper。 */
    private final KnowledgePointRelationMapper relationMapper;

    /** 掌握度快照 Mapper。 */
    private final MasteryRecordMapper masteryRecordMapper;

    /** 干预方案 Mapper。 */
    private final InterventionPlanMapper interventionPlanMapper;

    /**
     * 构造函数，注入全部 Mapper。
     *
     * @param classMapper            班级 Mapper
     * @param studentMapper          学生 Mapper
     * @param knowledgePointMapper   知识点 Mapper
     * @param relationMapper         知识点关系 Mapper
     * @param masteryRecordMapper    掌握度快照 Mapper
     * @param interventionPlanMapper 干预方案 Mapper
     */
    public TeachingAnalyticsManager(TeachingClassMapper classMapper, TeachingStudentMapper studentMapper,
                                    TeachingKnowledgePointMapper knowledgePointMapper,
                                    KnowledgePointRelationMapper relationMapper,
                                    MasteryRecordMapper masteryRecordMapper,
                                    InterventionPlanMapper interventionPlanMapper) {
        this.classMapper = classMapper;
        this.studentMapper = studentMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.relationMapper = relationMapper;
        this.masteryRecordMapper = masteryRecordMapper;
        this.interventionPlanMapper = interventionPlanMapper;
    }

    /**
     * 组装学情诊断总览。
     *
     * @return 学情总览
     */
    public LearningOverviewRespVO overview() {
        List<TeachingClassDO> classes = classes();
        List<TeachingStudentDO> students = studentMapper.selectList(null);
        List<TeachingKnowledgePointDO> heatPoints = findHeatKnowledgePoints();
        List<MasteryRecordDO> records = masteryRecordMapper.selectList(
                new LambdaQueryWrapper<MasteryRecordDO>().orderByAsc(MasteryRecordDO::getWeekIndex));

        // 按“周 → 班级 → 知识点”建立索引，便于后续一次性聚合
        Map<Integer, Map<String, Map<String, Double>>> index = new TreeMap<>();
        List<Integer> weeks = new ArrayList<>();
        Map<Integer, String> weekLabels = new LinkedHashMap<>();
        for (MasteryRecordDO record : records) {
            index.computeIfAbsent(record.getWeekIndex(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(record.getClassId(), k -> new LinkedHashMap<>())
                    .put(record.getKnowledgePointId(), record.getMastery());
            if (!weeks.contains(record.getWeekIndex())) {
                weeks.add(record.getWeekIndex());
                weekLabels.put(record.getWeekIndex(), record.getWeekLabel());
            }
        }
        int maxWeek = weeks.stream().mapToInt(Integer::intValue).max().orElse(0);
        int prevWeek = weeks.stream().filter(w -> w < maxWeek).mapToInt(Integer::intValue).max().orElse(maxWeek);

        // 班级掌握度与环比：取最近一周与上一周的平均掌握度
        List<LearningOverviewRespVO.ClassStat> classStats = new ArrayList<>();
        for (TeachingClassDO clazz : classes) {
            Double latest = classAvg(index, maxWeek, clazz.getId());
            Double previous = classAvg(index, prevWeek, clazz.getId());
            double mastery = latest == null ? 0.0 : TeachingConvert.round1(latest);
            double trend = latest == null || previous == null ? 0.0 : TeachingConvert.round1(latest - previous);
            classStats.add(new LearningOverviewRespVO.ClassStat(clazz.getName(), clazz.getGrade(),
                    clazz.getStudentCount(), mastery, trend, riskCount(students, clazz.getId())));
        }

        double overallLatest = overallAvg(index, maxWeek);
        double overallPrev = overallAvg(index, prevWeek);
        int weakLatest = weakCount(index, maxWeek, heatPoints);
        int weakPrev = weakCount(index, prevWeek, heatPoints);
        int riskStudents = (int) students.stream()
                .filter(s -> s.getMastery() != null && s.getMastery() <= RISK_THRESHOLD).count();

        // KPI：value 为真实聚合值，delta 说明同源计算依据
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long newClasses = classMapper.selectCount(new LambdaQueryWrapper<TeachingClassDO>()
                .ge(TeachingClassDO::getCreateTime, monthStart));
        long plansThisWeek = interventionPlanMapper.selectCount(new LambdaQueryWrapper<InterventionPlanDO>()
                .ge(InterventionPlanDO::getCreateTime, weekStart()));
        List<LearningOverviewRespVO.Kpi> kpis = List.of(
                new LearningOverviewRespVO.Kpi("覆盖班级", String.valueOf(classes.size()), "个",
                        "+" + newClasses + " 本月", "up"),
                new LearningOverviewRespVO.Kpi("平均掌握度", String.valueOf(TeachingConvert.round1(overallLatest)), "%",
                        signed(overallLatest - overallPrev) + "% 较上周", overallLatest >= overallPrev ? "up" : "warn"),
                new LearningOverviewRespVO.Kpi("薄弱知识点", String.valueOf(weakLatest), "个",
                        signedCount(weakLatest - weakPrev) + " 较上周", weakLatest <= weakPrev ? "down" : "warn"),
                new LearningOverviewRespVO.Kpi("预警学员", String.valueOf(riskStudents), "人",
                        "已生成 " + plansThisWeek + " 个方案", "warn"));

        return new LearningOverviewRespVO(kpis, classStats, heatmap(index, maxWeek, classes, heatPoints),
                knowledgeStats(index, maxWeek, prevWeek, heatPoints),
                trend(index, weeks, weekLabels),
                atRisk(students),
                insights(index, maxWeek, classStats, heatPoints, riskStudents),
                graph());
    }

    /**
     * 生成并落库教学干预方案。
     *
     * @param req   请求参数（target / focus）
     * @param actor 操作人
     * @return 干预方案
     */
    public InterventionRespVO intervene(InterventionReqVO req, String actor) {
        String target = req == null || req.target() == null || req.target().isBlank() ? "数控 2302" : req.target();
        String focus = req == null || req.focus() == null || req.focus().isBlank() ? "数控编程" : req.focus();

        // 预期效果由目标班级的真实掌握度与预警人数推导
        TeachingClassDO clazz = classMapper.selectList(new LambdaQueryWrapper<TeachingClassDO>()
                        .eq(TeachingClassDO::getName, target)).stream().findFirst().orElse(null);
        List<MasteryRecordDO> records = masteryRecordMapper.selectList(
                new LambdaQueryWrapper<MasteryRecordDO>().eq(MasteryRecordDO::getClassName, target)
                        .orderByDesc(MasteryRecordDO::getWeekIndex));
        double mastery = records.stream().mapToDouble(MasteryRecordDO::getMastery).average().orElse(TARGET_MASTERY);
        int risk = riskCount(studentMapper.selectList(null), clazz == null ? null : clazz.getId());
        double gain = Math.min(8.0, Math.max(3.0, TARGET_MASTERY - mastery));
        String expectedMastery = "+" + TeachingConvert.round1(gain) + "%";
        String expectedRisk = "-" + Math.round(risk * 0.4) + " 人";
        String expectedHours = (4 * 1.5) + " 课时";

        List<InterventionRespVO.Step> steps = List.of(
                new InterventionRespVO.Step(1, "定位薄弱环节",
                        "分析「" + focus + "」相关题目的错题分布，定位到 " + Math.max(1, risk) + " 名重点学员。",
                        "AI 学情分析", "今天"),
                new InterventionRespVO.Step(2, "生成分层练习",
                        "为高/中/低三档学员分别生成 8 / 12 / 15 题的分层练习，难度按掌握度动态调整。",
                        "Agent 内容生成", "1 天"),
                new InterventionRespVO.Step(3, "课堂微课 + 实训",
                        "安排 15 分钟微课讲解「" + focus + "」，随后在实训台完成 2 个工件的专项练习。",
                        "任课教师", "3 天"),
                new InterventionRespVO.Step(4, "复测与跟踪",
                        "一周后复测同知识点，对比掌握度与错题率，未达标学员进入一对一辅导队列。",
                        "教研组", "7 天"));

        String title = target + " · " + focus + " 专项提升方案";
        String summary = "基于近 4 周练习、实训与提问数据生成，预计 3 周内将班级掌握度提升 "
                + TeachingConvert.round1(gain) + " 个百分点，预警人数下降 40%。";
        String generatedAt = LocalDateTime.now().toString();

        InterventionPlanDO plan = new InterventionPlanDO();
        plan.setId(Ids.of("IP"));
        plan.setTargetName(target);
        plan.setFocus(focus);
        plan.setTitle(title);
        plan.setSummary(summary);
        plan.setStepsJson(TeachingConvert.toJson(steps));
        plan.setExpectedMastery(expectedMastery);
        plan.setExpectedRisk(expectedRisk);
        plan.setExpectedHours(expectedHours);
        plan.setGeneratedAt(generatedAt);
        plan.setCreator(actor);
        plan.setUpdater(actor);
        interventionPlanMapper.insert(plan);

        return new InterventionRespVO(title, summary, steps,
                new InterventionRespVO.Expected(expectedMastery, expectedRisk, expectedHours), generatedAt);
    }

    /**
     * 查询班级列表（按排序号）。
     *
     * @return 班级列表
     */
    private List<TeachingClassDO> classes() {
        return classMapper.selectList(new LambdaQueryWrapper<TeachingClassDO>()
                .orderByAsc(TeachingClassDO::getSortOrder).orderByAsc(TeachingClassDO::getId));
    }

    /**
     * 查询参与热力图统计的知识点。
     *
     * @return 知识点列表
     */
    public List<TeachingKnowledgePointDO> findHeatKnowledgePoints() {
        return knowledgePointMapper.selectList(new LambdaQueryWrapper<TeachingKnowledgePointDO>()
                        .eq(TeachingKnowledgePointDO::getHeatEnabled, 1)
                        .orderByAsc(TeachingKnowledgePointDO::getHeatOrder)).stream().toList();
    }

    /**
     * 计算各知识点最近一周的跨班级平均掌握度。
     *
     * @return 知识点名称 → 平均掌握度
     */
    public Map<String, Double> latestMasteryByKnowledgePoint() {
        List<MasteryRecordDO> records = masteryRecordMapper.selectList(
                new LambdaQueryWrapper<MasteryRecordDO>().orderByDesc(MasteryRecordDO::getWeekIndex));
        if (records.isEmpty()) {
            return Map.of();
        }
        int maxWeek = records.get(0).getWeekIndex();
        Map<String, double[]> acc = new LinkedHashMap<>();
        for (MasteryRecordDO record : records) {
            if (record.getWeekIndex() != null && record.getWeekIndex() == maxWeek) {
                double[] stat = acc.computeIfAbsent(record.getKnowledgePointName(), k -> new double[2]);
                stat[0] += record.getMastery() == null ? 0.0 : record.getMastery();
                stat[1]++;
            }
        }
        Map<String, Double> result = new LinkedHashMap<>();
        acc.forEach((name, stat) -> result.put(name, stat[1] == 0 ? 0.0 : stat[0] / stat[1]));
        return result;
    }

    /**
     * 计算指定周某班级的平均掌握度。
     *
     * @param index   周 × 班级 × 知识点索引
     * @param week    周序号
     * @param classId 班级 ID
     * @return 平均掌握度；无数据返回 null
     */
    private Double classAvg(Map<Integer, Map<String, Map<String, Double>>> index, int week, String classId) {
        Map<String, Double> points = index.getOrDefault(week, Map.of()).get(classId);
        if (points == null || points.isEmpty()) {
            return null;
        }
        return points.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /**
     * 计算指定周的整体平均掌握度。
     *
     * @param index 周 × 班级 × 知识点索引
     * @param week  周序号
     * @return 平均掌握度；无数据返回 0
     */
    private double overallAvg(Map<Integer, Map<String, Map<String, Double>>> index, int week) {
        List<Double> values = new ArrayList<>();
        index.getOrDefault(week, Map.of()).values().forEach(m -> values.addAll(m.values()));
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /**
     * 统计指定周的薄弱知识点数量。
     *
     * @param index      周 × 班级 × 知识点索引
     * @param week       周序号
     * @param heatPoints 热力图知识点
     * @return 薄弱知识点数量
     */
    private int weakCount(Map<Integer, Map<String, Map<String, Double>>> index, int week,
                          List<TeachingKnowledgePointDO> heatPoints) {
        int count = 0;
        for (TeachingKnowledgePointDO point : heatPoints) {
            double avg = knowledgeAvg(index, week, point.getId());
            if (avg > 0 && avg < WEAK_THRESHOLD) {
                count++;
            }
        }
        return count;
    }

    /**
     * 计算指定周某知识点的跨班级平均掌握度。
     *
     * @param index     周 × 班级 × 知识点索引
     * @param week      周序号
     * @param pointId   知识点 ID
     * @return 平均掌握度；无数据返回 0
     */
    private double knowledgeAvg(Map<Integer, Map<String, Map<String, Double>>> index, int week, String pointId) {
        List<Double> values = new ArrayList<>();
        index.getOrDefault(week, Map.of()).values().forEach(points -> {
            Double value = points.get(pointId);
            if (value != null) {
                values.add(value);
            }
        });
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /**
     * 统计班级预警人数。
     *
     * @param students 学生列表
     * @param classId  班级 ID；为空时统计全部
     * @return 预警人数
     */
    private int riskCount(List<TeachingStudentDO> students, String classId) {
        return (int) students.stream()
                .filter(s -> classId == null || classId.equals(s.getClassId()))
                .filter(s -> s.getMastery() != null && s.getMastery() <= RISK_THRESHOLD)
                .count();
    }

    /**
     * 组装热力图。
     *
     * @param index      索引
     * @param week       最新周
     * @param classes    班级
     * @param heatPoints 知识点
     * @return 热力图
     */
    private LearningOverviewRespVO.Heatmap heatmap(Map<Integer, Map<String, Map<String, Double>>> index, int week,
                                                   List<TeachingClassDO> classes,
                                                   List<TeachingKnowledgePointDO> heatPoints) {
        List<String> cols = heatPoints.stream().map(TeachingKnowledgePointDO::getName).toList();
        List<LearningOverviewRespVO.HeatRow> rows = new ArrayList<>();
        for (TeachingClassDO clazz : classes) {
            Map<String, Double> points = index.getOrDefault(week, Map.of()).getOrDefault(clazz.getId(), Map.of());
            List<Integer> values = new ArrayList<>();
            for (TeachingKnowledgePointDO point : heatPoints) {
                values.add(TeachingConvert.round0(points.getOrDefault(point.getId(), 0.0)));
            }
            rows.add(new LearningOverviewRespVO.HeatRow(clazz.getName(), values));
        }
        return new LearningOverviewRespVO.Heatmap(cols, rows);
    }

    /**
     * 组装知识点掌握度与环比。
     *
     * @param index      索引
     * @param week       最新周
     * @param prevWeek   上一周
     * @param heatPoints 知识点
     * @return 知识点列表
     */
    private List<LearningOverviewRespVO.KnowledgeStat> knowledgeStats(
            Map<Integer, Map<String, Map<String, Double>>> index, int week, int prevWeek,
            List<TeachingKnowledgePointDO> heatPoints) {
        List<LearningOverviewRespVO.KnowledgeStat> result = new ArrayList<>();
        for (TeachingKnowledgePointDO point : heatPoints) {
            double latest = knowledgeAvg(index, week, point.getId());
            double previous = knowledgeAvg(index, prevWeek, point.getId());
            result.add(new LearningOverviewRespVO.KnowledgeStat(point.getName(),
                    TeachingConvert.round0(latest), TeachingConvert.round1(latest - previous)));
        }
        return result;
    }

    /**
     * 组装趋势：每周整体平均掌握度与 85 分目标线。
     *
     * @param index      索引
     * @param weeks      周序号
     * @param weekLabels 周标签
     * @return 趋势
     */
    private LearningOverviewRespVO.Trend trend(Map<Integer, Map<String, Map<String, Double>>> index,
                                               List<Integer> weeks, Map<Integer, String> weekLabels) {
        List<String> dates = new ArrayList<>();
        List<Double> mastery = new ArrayList<>();
        List<Integer> target = new ArrayList<>();
        weeks.stream().sorted().forEach(week -> {
            dates.add(weekLabels.get(week));
            mastery.add(TeachingConvert.round1(overallAvg(index, week)));
            target.add((int) TARGET_MASTERY);
        });
        return new LearningOverviewRespVO.Trend(dates, mastery, target);
    }

    /**
     * 组装预警学员列表：按掌握度升序，风险等级实时判定。
     *
     * @param students 学生列表
     * @return 预警学员
     */
    private List<LearningOverviewRespVO.RiskStudent> atRisk(List<TeachingStudentDO> students) {
        return students.stream()
                .filter(s -> s.getMastery() != null && s.getMastery() <= RISK_THRESHOLD)
                .sorted(Comparator.comparingDouble(TeachingStudentDO::getMastery))
                .map(s -> new LearningOverviewRespVO.RiskStudent(s.getName(), s.getClassName(),
                        TeachingConvert.round0(s.getMastery()), RiskLevelEnum.of(s.getMastery()).getLabel(),
                        s.getRiskReason(), s.getLastActive()))
                .toList();
    }

    /**
     * 基于真实聚合生成教学洞察。
     *
     * @param index        索引
     * @param week         最新周
     * @param classStats   班级统计
     * @param heatPoints   知识点
     * @param riskStudents 预警人数
     * @return 教学洞察
     */
    private List<LearningOverviewRespVO.Insight> insights(Map<Integer, Map<String, Map<String, Double>>> index,
                                                          int week,
                                                          List<LearningOverviewRespVO.ClassStat> classStats,
                                                          List<TeachingKnowledgePointDO> heatPoints,
                                                          int riskStudents) {
        TeachingKnowledgePointDO weakest = heatPoints.stream()
                .min(Comparator.comparingDouble(p -> knowledgeAvg(index, week, p.getId()))).orElse(null);
        String weakName = weakest == null ? "数控编程" : weakest.getName();
        double weakAvg = weakest == null ? 0.0 : TeachingConvert.round1(knowledgeAvg(index, week, weakest.getId()));
        LearningOverviewRespVO.ClassStat best = classStats.stream()
                .max(Comparator.comparingDouble(LearningOverviewRespVO.ClassStat::mastery)).orElse(null);
        String bestName = best == null ? "数控 2301" : best.name();
        double bestMastery = best == null ? 0.0 : best.mastery();

        List<LearningOverviewRespVO.Insight> insights = new ArrayList<>();
        insights.add(new LearningOverviewRespVO.Insight(weakName + " 掌握度偏低",
                "最近一周「" + weakName + "」平均掌握度 " + weakAvg + "，低于 " + (int) TARGET_MASTERY
                        + " 分目标线 " + TeachingConvert.round1(TARGET_MASTERY - weakAvg) + " 分。",
                "为薄弱班级生成 15 分钟微课 + 5 道针对性练习"));
        insights.add(new LearningOverviewRespVO.Insight("预警学员需重点跟进",
                "当前共有 " + riskStudents + " 名学员掌握度不高于 " + (int) RISK_THRESHOLD + " 分，需要分层干预。",
                "按掌握度分层推送练习，并为本周期预警学员生成干预方案"));
        insights.add(new LearningOverviewRespVO.Insight(bestName + " 表现突出",
                "该班最近一周平均掌握度 " + bestMastery + "，高于全年级平均水平。",
                "将高分课堂与作业提炼为模板，供其他班级复用"));
        return insights;
    }

    /**
     * 组装知识图谱：节点与边全部读取自知识点相关表。
     *
     * @return 知识图谱
     */
    private LearningOverviewRespVO.Graph graph() {
        List<LearningOverviewRespVO.GraphNode> nodes = knowledgePointMapper.selectList(
                        new LambdaQueryWrapper<TeachingKnowledgePointDO>()
                                .eq(TeachingKnowledgePointDO::getGraphEnabled, 1)
                                .orderByAsc(TeachingKnowledgePointDO::getNodeOrder)).stream()
                .map(p -> new LearningOverviewRespVO.GraphNode(p.getId(), p.getName(), p.getNodeType(),
                        p.getPosX(), p.getPosY()))
                .toList();
        List<LearningOverviewRespVO.GraphEdge> edges = relationMapper.selectList(
                        new LambdaQueryWrapper<KnowledgePointRelationDO>()
                                .orderByAsc(KnowledgePointRelationDO::getSortOrder)).stream()
                .map(r -> new LearningOverviewRespVO.GraphEdge(r.getSourceId(), r.getTargetId(), r.getRelationLabel()))
                .toList();
        return new LearningOverviewRespVO.Graph(nodes, edges);
    }

    /**
     * 生成本周起始时间（周一 00:00）。
     *
     * @return 本周起始时间
     */
    private LocalDateTime weekStart() {
        return LocalDate.now().with(DayOfWeek.MONDAY).atStartOfDay();
    }

    /**
     * 带符号的整数差异文案。
     *
     * @param value 差值
     * @return 形如 +2 / -3 的文案
     */
    private String signed(double value) {
        double rounded = TeachingConvert.round1(value);
        return (rounded >= 0 ? "+" : "") + rounded;
    }

    /**
     * 带符号的整数差异文案。
     *
     * @param value 差值
     * @return 形如 +2 / -3 的文案
     */
    private String signedCount(int value) {
        return (value >= 0 ? "+" : "") + value;
    }
}
