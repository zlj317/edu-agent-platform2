package com.eduagent.module.teaching.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingScenariosRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.TeachingStudentDO;
import com.eduagent.module.teaching.dal.dataobject.TrainingScenarioDO;
import com.eduagent.module.teaching.dal.dataobject.TrainingSessionDO;
import com.eduagent.module.teaching.dal.mapper.TeachingStudentMapper;
import com.eduagent.module.teaching.dal.mapper.TrainingScenarioMapper;
import com.eduagent.module.teaching.dal.mapper.TrainingSessionMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 实训管理管理器：场景读取、陪练评分与统计聚合。
 *
 * <p>评分采用旧版确定性规则（基础 72 分 + 轮次加成 + 场景哈希偏置，上限 98），
 * 但每次评分都会写入 {@code training_session}，历史记录与通过率、平均分、最优场景均由数据库聚合。</p>
 */
@Component
public class TrainingManager {

    /** 通过分数线。 */
    private static final int PASS_SCORE = 75;

    /** 场景 Mapper。 */
    private final TrainingScenarioMapper scenarioMapper;

    /** 会话 Mapper。 */
    private final TrainingSessionMapper sessionMapper;

    /** 学生 Mapper。 */
    private final TeachingStudentMapper studentMapper;

    /**
     * 构造函数，注入 Mapper。
     *
     * @param scenarioMapper 场景 Mapper
     * @param sessionMapper  会话 Mapper
     * @param studentMapper  学生 Mapper
     */
    public TrainingManager(TrainingScenarioMapper scenarioMapper, TrainingSessionMapper sessionMapper,
                           TeachingStudentMapper studentMapper) {
        this.scenarioMapper = scenarioMapper;
        this.sessionMapper = sessionMapper;
        this.studentMapper = studentMapper;
    }

    /**
     * 查询实训场景库、最近历史与评分统计。
     *
     * @return 场景响应
     */
    public TrainingScenariosRespVO scenarios() {
        List<TrainingScenariosRespVO.Scenario> scenarios = scenarioMapper.selectList(
                        new LambdaQueryWrapper<TrainingScenarioDO>()
                                .orderByAsc(TrainingScenarioDO::getSortOrder)).stream()
                .map(this::toScenario).toList();

        List<TrainingSessionDO> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<TrainingSessionDO>()
                        .orderByDesc(TrainingSessionDO::getCreateTime)
                        .orderByDesc(TrainingSessionDO::getId));
        List<TrainingScenariosRespVO.History> history = sessions.stream().limit(5)
                .map(s -> new TrainingScenariosRespVO.History(historyDate(s.getEvaluatedAt()), s.getScenarioTitle(),
                        s.getScore(), s.getPassFlag() != null && s.getPassFlag() == 1))
                .toList();

        int total = sessions.size();
        long pass = sessions.stream().filter(s -> s.getPassFlag() != null && s.getPassFlag() == 1).count();
        double avg = sessions.stream().filter(s -> s.getScore() != null)
                .mapToInt(TrainingSessionDO::getScore).average().orElse(0.0);
        // 最优场景：按场景标题分组后的平均分最高者
        Map<String, List<TrainingSessionDO>> byTitle = new LinkedHashMap<>();
        sessions.forEach(s -> byTitle.computeIfAbsent(s.getScenarioTitle(), k -> new ArrayList<>()).add(s));
        String best = byTitle.entrySet().stream()
                .max(Comparator.comparingDouble(e -> e.getValue().stream()
                        .filter(s -> s.getScore() != null).mapToInt(TrainingSessionDO::getScore).average().orElse(0.0)))
                .map(Map.Entry::getKey).orElse("");
        double passRate = total == 0 ? 0.0 : TeachingConvert.round1(pass * 100.0 / total);
        TrainingScenariosRespVO.Stats stats = new TrainingScenariosRespVO.Stats(total,
                passRate + "%", TeachingConvert.round1(avg), best);
        return new TrainingScenariosRespVO(scenarios, history, stats);
    }

    /**
     * 执行实训评分并落库。
     *
     * @param req   请求参数（rounds / scenarioId）
     * @param actor 学员（当前登录用户）
     * @return 评分结果
     */
    public TrainingEvaluateRespVO evaluate(TrainingEvaluateReqVO req, String actor) {
        int rounds = req == null || req.rounds() == null ? 0 : req.rounds().size();
        String scenarioId = req == null || req.scenarioId() == null || req.scenarioId().isBlank()
                ? "SC-01" : req.scenarioId();
        // 场景哈希偏置保证同一场景得分稳定，轮次越多得分越高
        int seed = Math.abs(scenarioId.hashCode()) % 7;
        int score = Math.min(98, 72 + Math.min(rounds, 5) * 4 + seed);
        String level = score >= 90 ? "优秀" : score >= 80 ? "良好" : score >= 70 ? "合格" : "待提升";

        List<TrainingEvaluateRespVO.Dimension> dimensions = List.of(
                new TrainingEvaluateRespVO.Dimension("安全规范", Math.min(100, score + 4)),
                new TrainingEvaluateRespVO.Dimension("步骤完整性", Math.max(60, score - 3)),
                new TrainingEvaluateRespVO.Dimension("诊断准确性", Math.min(100, score + 1)),
                new TrainingEvaluateRespVO.Dimension("沟通表达", Math.max(62, score - 1)));
        List<String> strengths = List.of(
                "处置顺序清晰，先断电验电再动手排查",
                "能主动向现场人员确认设备状态与报警信息");
        List<String> improvements = List.of(
                "报警复位后未说明试运行与观察项，建议补充复产确认清单",
                "对伺服负载异常的判断可结合历史趋势，避免只做单点排查");
        String suggestion = "建议再完成 2 次同类场景陪练，并复习《数控设备报警处置手册》第 3 章；重点练习复产前的安全确认口述。";
        TrainingEvaluateRespVO.Radar radar = new TrainingEvaluateRespVO.Radar(
                List.of("安全规范", "步骤完整性", "诊断准确性", "沟通表达", "效率"),
                List.of(Math.min(100, score + 4), Math.max(60, score - 3), Math.min(100, score + 1),
                        Math.max(62, score - 1), Math.max(58, score - 5)));

        TrainingScenarioDO scenario = scenarioMapper.selectById(scenarioId);
        String title = scenario == null ? "实训陪练" : scenario.getTitle();
        TeachingStudentDO student = studentMapper.selectList(new LambdaQueryWrapper<TeachingStudentDO>()
                        .eq(TeachingStudentDO::getName, actor)).stream().findFirst().orElse(null);
        String className = student == null ? "未分班" : student.getClassName();

        TrainingSessionDO session = new TrainingSessionDO();
        session.setId(Ids.of("TS"));
        session.setScenarioId(scenarioId);
        session.setScenarioTitle(title);
        session.setStudentName(actor);
        session.setClassName(className);
        session.setScore(score);
        session.setLevel(level);
        session.setPassFlag(score >= PASS_SCORE ? 1 : 0);
        session.setRoundCount(rounds);
        session.setDimensionsJson(TeachingConvert.toJson(dimensions));
        session.setStrengthsJson(TeachingConvert.toJson(strengths));
        session.setImprovementsJson(TeachingConvert.toJson(improvements));
        session.setSuggestion(suggestion);
        session.setEvaluatedAt(TeachingConvert.now());
        session.setCreator(actor);
        session.setUpdater(actor);
        sessionMapper.insert(session);

        return new TrainingEvaluateRespVO(score, level, dimensions, strengths, improvements, suggestion, radar);
    }

    /**
     * 场景 DO 转 VO：解析分步对话与评分量表 JSON。
     *
     * @param scenario 场景 DO
     * @return 场景 VO
     */
    private TrainingScenariosRespVO.Scenario toScenario(TrainingScenarioDO scenario) {
        List<TrainingScenariosRespVO.Step> steps = TeachingConvert.readList(
                scenario.getStepsJson(), TrainingScenariosRespVO.Step.class);
        TrainingScenariosRespVO.Rubric rubric = TeachingConvert.read(
                scenario.getRubricJson(), TrainingScenariosRespVO.Rubric.class);
        if (rubric == null) {
            rubric = new TrainingScenariosRespVO.Rubric(List.of());
        }
        return new TrainingScenariosRespVO.Scenario(scenario.getId(), scenario.getTitle(), scenario.getRoleName(),
                scenario.getScene(), scenario.getBackground(), scenario.getDifficulty(), scenario.getMinutes(),
                TeachingConvert.splitCsv(scenario.getSkills()), scenario.getOpening(), steps, rubric);
    }

    /**
     * 从评测时间中截取 MM-DD 作为历史记录日期。
     *
     * @param evaluatedAt 评测时间（yyyy-MM-dd HH:mm:ss）
     * @return MM-DD；格式不符时返回原值
     */
    private String historyDate(String evaluatedAt) {
        if (evaluatedAt != null && evaluatedAt.length() >= 10) {
            return evaluatedAt.substring(5, 10);
        }
        return evaluatedAt;
    }
}
