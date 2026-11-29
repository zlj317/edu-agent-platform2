package com.eduagent.module.teaching.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.common.Ids;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.AssessmentPaperDO;
import com.eduagent.module.teaching.dal.dataobject.AssessmentQuestionDO;
import com.eduagent.module.teaching.dal.dataobject.AssessmentResultDO;
import com.eduagent.module.teaching.dal.dataobject.LearningPathDO;
import com.eduagent.module.teaching.dal.dataobject.LearningPathStageDO;
import com.eduagent.module.teaching.dal.dataobject.LessonPlanDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingCourseDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingStudentDO;
import com.eduagent.module.teaching.dal.mapper.AssessmentPaperMapper;
import com.eduagent.module.teaching.dal.mapper.AssessmentQuestionMapper;
import com.eduagent.module.teaching.dal.mapper.AssessmentResultMapper;
import com.eduagent.module.teaching.dal.mapper.LearningPathMapper;
import com.eduagent.module.teaching.dal.mapper.LearningPathStageMapper;
import com.eduagent.module.teaching.dal.mapper.LessonPlanMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingCourseMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingStudentMapper;
import com.eduagent.module.teaching.enums.TeachingTemplateEnum;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教学内容管理器：智能备课、智能组卷与批改、个性化学习路径。
 *
 * <p>生成规则沿用旧版的确定性规则引擎（同一入参得到稳定结果），但所有结果都会真实落库：
 * 教案写入 {@code lesson_plan}，试卷与题目写入 {@code assessment_paper} / {@code assessment_question}，
 * 批改写入 {@code assessment_result}，路径与阶段写入 {@code learning_path} / {@code learning_path_stage}。</p>
 */
@Component
@Transactional(rollbackFor = Exception.class)
public class ContentManager {

    /** 题目数量下限。 */
    private static final int MIN_QUESTIONS = 5;

    /** 题目数量上限。 */
    private static final int MAX_QUESTIONS = 20;

    /** 路径周期下限。 */
    private static final int MIN_WEEKS = 4;

    /** 路径周期上限。 */
    private static final int MAX_WEEKS = 16;

    /** 教案 Mapper。 */
    private final LessonPlanMapper lessonPlanMapper;

    /** 课程 Mapper。 */
    private final TeachingCourseMapper courseMapper;

    /** 试卷 Mapper。 */
    private final AssessmentPaperMapper paperMapper;

    /** 试题 Mapper。 */
    private final AssessmentQuestionMapper questionMapper;

    /** 批改结果 Mapper。 */
    private final AssessmentResultMapper resultMapper;

    /** 路径 Mapper。 */
    private final LearningPathMapper pathMapper;

    /** 路径阶段 Mapper。 */
    private final LearningPathStageMapper stageMapper;

    /** 学生 Mapper。 */
    private final TeachingStudentMapper studentMapper;

    /**
     * 构造函数，注入 Mapper。
     *
     * @param lessonPlanMapper 教案 Mapper
     * @param courseMapper     课程 Mapper
     * @param paperMapper      试卷 Mapper
     * @param questionMapper   试题 Mapper
     * @param resultMapper     批改结果 Mapper
     * @param pathMapper       路径 Mapper
     * @param stageMapper      路径阶段 Mapper
     * @param studentMapper    学生 Mapper
     */
    public ContentManager(LessonPlanMapper lessonPlanMapper, TeachingCourseMapper courseMapper,
                          AssessmentPaperMapper paperMapper,
                          AssessmentQuestionMapper questionMapper, AssessmentResultMapper resultMapper,
                          LearningPathMapper pathMapper, LearningPathStageMapper stageMapper,
                          TeachingStudentMapper studentMapper) {
        this.lessonPlanMapper = lessonPlanMapper;
        this.courseMapper = courseMapper;
        this.paperMapper = paperMapper;
        this.questionMapper = questionMapper;
        this.resultMapper = resultMapper;
        this.pathMapper = pathMapper;
        this.stageMapper = stageMapper;
        this.studentMapper = studentMapper;
    }

    /* ------------------------------ 智能备课 ------------------------------ */

    /**
     * 查询课程列表，按排序号升序。
     *
     * @return 课程列表
     */
    public List<TeachingCourseDO> findCourses() {
        return courseMapper.selectList(new LambdaQueryWrapper<TeachingCourseDO>()
                .orderByAsc(TeachingCourseDO::getSortOrder));
    }

    /**
     * 查询教案列表，按创建时间与 ID 倒序。
     *
     * @return 教案列表
     */
    public List<LessonPlanDO> findLessonPlans() {
        return lessonPlanMapper.selectList(new LambdaQueryWrapper<LessonPlanDO>()
                .orderByDesc(LessonPlanDO::getCreateTime)
                .orderByDesc(LessonPlanDO::getId));
    }

    /**
     * 生成教案并落库。
     *
     * @param req    生成参数
     * @param actor  操作人
     * @param status 教案状态（已采用 / 待确认）
     * @return 教案结构
     */
    public LessonGenerateRespVO generateLesson(LessonGenerateReqVO req, String actor, String status) {
        String courseId = text(req == null ? null : req.course(), "nc");
        String topic = text(req == null ? null : req.topic(), defaultTopic(courseId));
        String templateId = text(req == null ? null : req.template(), "integrated");
        String className = text(req == null ? null : req.className(), "数控 2302");
        int minutes = req == null || req.minutes() == null ? 90 : req.minutes();
        String focus = text(req == null ? null : req.focus(), "薄弱知识点与实操规范");
        String courseName = courseName(courseId);
        String templateName = TeachingTemplateEnum.of(templateId).getName();
        String generatedAt = TeachingConvert.now();

        List<String> objectives = List.of(
                "知识目标：能说明" + topic + "的核心概念、适用条件与安全要求，正确率不低于 85%。",
                "技能目标：能在" + Math.max(10, minutes / 6) + " 分钟内独立完成" + topic + "的规范操作，并通过互检。",
                "素养目标：形成先确认后操作、记录可追溯的职业习惯，主动参与小组复盘。");
        List<String> keyPoints = List.of(
                topic + "的标准操作流程与关键参数",
                "操作前后设备状态的确认与记录",
                "常见异常现象的识别与上报路径");
        List<String> difficulties = List.of(
                "参数设置与工艺条件的匹配关系",
                "异常发生时的排查顺序与安全边界",
                "从单项操作迁移到综合任务的能力");
        List<LessonGenerateRespVO.Phase> phases = List.of(
                new LessonGenerateRespVO.Phase("情境导入", Math.max(5, minutes / 12),
                        List.of("播放车间真实案例视频，抛出问题：" + topic + "失误会带来什么后果？",
                                "发布任务单与评价量表，明确本课产出"), "AI 生成情境与追问"),
                new LessonGenerateRespVO.Phase("知识建构", Math.max(10, minutes / 5),
                        List.of("结合三维动画讲解" + topic + "原理与参数",
                                "对比正确/错误案例，提炼操作要点",
                                "随堂 3 题快测，实时查看正确率"), "AI 依据学情推送分层讲解"),
                new LessonGenerateRespVO.Phase("示范与模仿", Math.max(15, minutes / 3),
                        List.of("教师完整示范并口述关键步骤", "学生分组复述流程，组内互检",
                                "教师针对高频错误二次示范"), "AI 识别操作要点遗漏并提示"),
                new LessonGenerateRespVO.Phase("分层实操", Math.max(15, minutes / 3),
                        List.of("基础组：跟随引导单完成标准任务", "进阶组：增加参数变化与异常处理",
                                "挑战组：自主设计工艺并说明依据"), "AI 分组下发任务与资源"),
                new LessonGenerateRespVO.Phase("复盘评价", Math.max(5, minutes / 10),
                        List.of("展示 2 组作品，按量表互评", "AI 汇总共性问题并生成补救练习",
                                "布置课后拓展与安全提醒"), "AI 生成课堂报告与作业"));
        List<LessonGenerateRespVO.Layer> layers = List.of(
                new LessonGenerateRespVO.Layer("基础", "标准任务：按引导单完成" + topic,
                        "提供步骤卡与参数表，允许查阅手册", List.of("操作引导单", "参数速查表")),
                new LessonGenerateRespVO.Layer("进阶", "变式任务：更换工况并调整参数",
                        "给出 2 组工况数据，要求说明调整依据", List.of("工况数据表", "对比案例")),
                new LessonGenerateRespVO.Layer("挑战", "综合任务：设计工艺并处理突发异常",
                        "只给目标与约束，需自行规划并接受答辩", List.of("任务书", "评价量表")));
        List<LessonGenerateRespVO.Resource> resources = List.of(
                new LessonGenerateRespVO.Resource("课件", courseName + " · " + topic + " 微课", "6 分 20 秒 · 含三维演示"),
                new LessonGenerateRespVO.Resource("动画", topic + " 原理交互演示", "可拖拽参数观察结果"),
                new LessonGenerateRespVO.Resource("题库", "针对" + topic + "的 12 道分层练习", "基础 6 / 进阶 4 / 挑战 2"),
                new LessonGenerateRespVO.Resource("案例", "车间真实失误案例复盘", "含处置记录与改进措施"));
        List<LessonGenerateRespVO.Board> board = List.of(
                new LessonGenerateRespVO.Board("主板书", List.of(
                        "流程：确认 → 设置 → 执行 → 复检 → 记录",
                        "关键参数：按工况匹配，禁止经验套用",
                        "安全：断电验电、双人确认")),
                new LessonGenerateRespVO.Board("副板书", List.of(
                        "高频错误：顺序颠倒 / 参数越界 / 记录缺失",
                        "今日任务：基础 · 进阶 · 挑战")));
        List<String> homework = List.of(
                "完成" + topic + "分层练习（基础必做，进阶选做）",
                "拍摄一段 60 秒操作复盘视频，口述关键步骤与安全确认",
                "预习下一任务，提交 1 个你最想弄清的问题");
        List<String> aiNotes = List.of(
                "本节课预计 6 名学生会在参数匹配环节出现困难，已准备对比案例。",
                "建议实操环节将动手快的学生安排为组内互检员，提升整体达标率。",
                "课后 48 小时内推送 5 道针对性练习，可覆盖本节课 82% 的薄弱点。");

        LessonGenerateRespVO vo = new LessonGenerateRespVO(courseName + " · " + topic, templateName, className,
                minutes, courseName, topic, focus, generatedAt, objectives, keyPoints, difficulties, phases,
                layers, resources, board, homework, aiNotes);

        LessonPlanDO plan = new LessonPlanDO();
        plan.setId(Ids.of("LP"));
        plan.setTitle(vo.title());
        plan.setTemplate(templateName);
        plan.setClassName(className);
        plan.setMinutes(minutes);
        plan.setCourse(courseName);
        plan.setTopic(topic);
        plan.setFocus(focus);
        plan.setStatus(status);
        plan.setResourceCount(resources.size());
        plan.setContentJson(TeachingConvert.toJson(vo));
        plan.setGeneratedAt(generatedAt);
        plan.setCreator(actor);
        plan.setUpdater(actor);
        lessonPlanMapper.insert(plan);
        return vo;
    }

    /* --------------------------- 智能组卷与批改 --------------------------- */

    /**
     * 查询题库题目（未关联试卷）。
     *
     * @return 题库题目列表
     */
    public List<AssessmentQuestionDO> findQuestionBank() {
        return questionMapper.selectList(
                new LambdaQueryWrapper<AssessmentQuestionDO>().isNull(AssessmentQuestionDO::getPaperId));
    }

    /**
     * 查询试卷列表，按创建时间与 ID 倒序。
     *
     * @return 试卷列表
     */
    public List<AssessmentPaperDO> findPapers() {
        return paperMapper.selectList(new LambdaQueryWrapper<AssessmentPaperDO>()
                .orderByDesc(AssessmentPaperDO::getCreateTime)
                .orderByDesc(AssessmentPaperDO::getId));
    }

    /**
     * 查询全部批改结果。
     *
     * @return 批改结果列表
     */
    public List<AssessmentResultDO> findAssessmentResults() {
        return resultMapper.selectList(null);
    }

    /**
     * 生成试卷并落库（题库题目复制为试卷题目）。
     *
     * @param req   组卷参数
     * @param actor 操作人
     * @return 试卷结构
     */
    public AssessmentPaperRespVO generatePaper(AssessmentPaperReqVO req, String actor) {
        List<String> knowledge = req == null || req.knowledge() == null ? List.of() : req.knowledge();
        int count = TeachingConvert.clamp(req == null || req.count() == null ? 12 : req.count(),
                MIN_QUESTIONS, MAX_QUESTIONS);
        int duration = req == null || req.duration() == null ? 45 : req.duration();
        String difficulty = text(req == null ? null : req.difficulty(), "均衡");

        List<AssessmentQuestionDO> bank = questionMapper.selectList(
                new LambdaQueryWrapper<AssessmentQuestionDO>().isNull(AssessmentQuestionDO::getPaperId));
        List<AssessmentQuestionDO> pool = new ArrayList<>();
        // 知识点优先：命中知识点的题目前置，其余作为补充
        if (!knowledge.isEmpty()) {
            bank.stream().filter(q -> knowledge.contains(q.getKnowledge())).forEach(pool::add);
            bank.stream().filter(q -> !knowledge.contains(q.getKnowledge())).forEach(pool::add);
        } else {
            pool.addAll(bank);
        }
        Comparator<AssessmentQuestionDO> byDifficulty =
                Comparator.comparingInt(q -> difficultyWeight(q.getDifficulty()));
        if ("基础为主".equals(difficulty)) {
            pool.sort(byDifficulty);
        } else if ("挑战为主".equals(difficulty)) {
            pool.sort(byDifficulty.reversed());
        }
        List<AssessmentQuestionDO> picked = new ArrayList<>(pool.subList(0, Math.min(count, pool.size())));

        List<AssessmentPaperRespVO.Question> questions = new ArrayList<>();
        List<String> covered = new ArrayList<>();
        Map<String, int[]> blueprint = new LinkedHashMap<>();
        int totalScore = 0;
        for (int i = 0; i < picked.size(); i++) {
            AssessmentQuestionDO q = picked.get(i);
            int score = q.getScore() == null ? 5 : q.getScore();
            totalScore += score;
            questions.add(new AssessmentPaperRespVO.Question(i + 1, q.getQuestionType(), q.getKnowledge(),
                    q.getDifficulty(), score, q.getStem(),
                    TeachingConvert.readList(q.getOptionsJson(), String.class)));
            if (!covered.contains(q.getKnowledge())) {
                covered.add(q.getKnowledge());
            }
            int[] stat = blueprint.computeIfAbsent(q.getQuestionType(), k -> new int[2]);
            stat[0]++;
            stat[1] += score;
        }
        List<AssessmentPaperRespVO.Blueprint> blueprintList = new ArrayList<>();
        blueprint.forEach((type, stat) ->
                blueprintList.add(new AssessmentPaperRespVO.Blueprint(type, stat[0], stat[1])));

        String paperId = "PAPER-" + (2300 + Math.toIntExact(paperMapper.selectCount(null)) + 1);
        String title = (knowledge.isEmpty() ? "综合能力" : String.join(" / ", knowledge)) + " · 智能组卷";
        String generatedAt = TeachingConvert.now();
        List<String> tips = List.of(
                "试卷按知识点覆盖优先、难度梯度递进生成，可直接导出 Word 或推送至班级。",
                "建议将挑战题作为选做，避免基础薄弱学生产生挫败感。");

        AssessmentPaperDO paper = new AssessmentPaperDO();
        paper.setId(paperId);
        paper.setTitle(title);
        paper.setQuestionCount(questions.size());
        paper.setTotalScore(totalScore);
        paper.setDuration(duration);
        paper.setDifficulty(difficulty);
        paper.setCoveredKnowledge(TeachingConvert.joinCsv(covered));
        paper.setBlueprintJson(TeachingConvert.toJson(blueprintList));
        paper.setTipsJson(TeachingConvert.toJson(tips));
        paper.setGeneratedAt(generatedAt);
        paper.setCreator(actor);
        paper.setUpdater(actor);
        paperMapper.insert(paper);

        // 试卷题目独立落库，批改时从库中读取，保证试卷内容固定
        for (int i = 0; i < picked.size(); i++) {
            AssessmentQuestionDO source = picked.get(i);
            AssessmentQuestionDO question = new AssessmentQuestionDO();
            question.setId(Ids.of("Q"));
            question.setPaperId(paperId);
            question.setQuestionNo(i + 1);
            question.setQuestionType(source.getQuestionType());
            question.setKnowledge(source.getKnowledge());
            question.setDifficulty(source.getDifficulty());
            question.setScore(source.getScore());
            question.setStem(source.getStem());
            question.setOptionsJson(source.getOptionsJson());
            question.setAnswer(source.getAnswer());
            question.setAnalysis(source.getAnalysis());
            question.setCreator(actor);
            question.setUpdater(actor);
            questionMapper.insert(question);
        }

        return new AssessmentPaperRespVO(paperId, title, questions.size(), totalScore, duration, difficulty,
                covered, blueprintList, questions, generatedAt, tips);
    }

    /**
     * 批改试卷并落库。
     *
     * @param req   批改参数
     * @param actor 操作人
     * @return 批改结果
     */
    public AssessmentGradeRespVO grade(AssessmentGradeReqVO req, String actor) {
        String paperId = req == null ? null : req.paperId();
        AssessmentPaperDO paper = paperId == null || paperId.isBlank() ? null : paperMapper.selectById(paperId);
        // 试卷不存在时按请求参数现场组卷，保证批改链路可用
        if (paper == null) {
            AssessmentPaperRespVO generated = generatePaper(new AssessmentPaperReqVO(
                    req == null ? null : req.knowledge(), req == null ? null : req.count(),
                    req == null ? null : req.duration(), req == null ? null : req.difficulty()), actor);
            paper = paperMapper.selectById(generated.paperId());
        }
        List<AssessmentQuestionDO> questions = questionMapper.selectList(
                new LambdaQueryWrapper<AssessmentQuestionDO>()
                        .eq(AssessmentQuestionDO::getPaperId, paper.getId())
                        .orderByAsc(AssessmentQuestionDO::getQuestionNo));

        List<AssessmentGradeRespVO.Item> items = new ArrayList<>();
        List<String> errorTypes = new ArrayList<>();
        Map<String, int[]> knowledgeStat = new LinkedHashMap<>();
        int earned = 0;
        int total = 0;
        int correctCount = 0;
        for (int i = 0; i < questions.size(); i++) {
            AssessmentQuestionDO q = questions.get(i);
            int score = q.getScore() == null ? 5 : q.getScore();
            total += score;
            // 旧版确定性批改规则：约每 6 题错 1 题，保证同一试卷结果稳定可复现
            boolean correct = i % 6 != 3;
            int[] stat = knowledgeStat.computeIfAbsent(q.getKnowledge(), k -> new int[2]);
            stat[1]++;
            if (correct) {
                earned += score;
                correctCount++;
                stat[0]++;
            } else {
                String type = errorType(q.getKnowledge());
                if (!errorTypes.contains(type)) {
                    errorTypes.add(type);
                }
            }
            items.add(new AssessmentGradeRespVO.Item(i + 1, q.getQuestionType(), q.getKnowledge(), q.getStem(),
                    correct, score, correct ? score : 0, q.getAnswer(),
                    correct ? q.getAnswer() : wrongAnswer(q),
                    q.getAnalysis()));
        }
        int score = total > 0 ? (int) Math.round(earned * 100.0 / total) : 0;
        String level = score >= 90 ? "优秀" : score >= 80 ? "良好" : score >= 60 ? "合格" : "待提升";

        List<AssessmentGradeRespVO.ErrorType> errorStats = new ArrayList<>();
        for (String type : errorTypes) {
            long num = items.stream().filter(it -> !Boolean.TRUE.equals(it.correct())
                    && type.equals(errorType(it.knowledge()))).count();
            errorStats.add(new AssessmentGradeRespVO.ErrorType(type, num,
                    items.isEmpty() ? 0.0 : TeachingConvert.round1(num * 100.0 / items.size())));
        }
        List<AssessmentGradeRespVO.KnowledgeRate> knowledgeRows = new ArrayList<>();
        knowledgeStat.forEach((name, stat) -> knowledgeRows.add(new AssessmentGradeRespVO.KnowledgeRate(
                name, stat[1] == 0 ? 0 : (int) Math.round(stat[0] * 100.0 / stat[1]), stat[1])));
        String weakest = knowledgeRows.stream()
                .min(Comparator.comparingInt(AssessmentGradeRespVO.KnowledgeRate::rate))
                .map(AssessmentGradeRespVO.KnowledgeRate::name).orElse("数控编程");

        // 班级平均分与低分人数均基于已落库的真实批改结果
        List<AssessmentResultDO> previous = resultMapper.selectList(null);
        double classAvg = previous.stream().filter(r -> r.getScore() != null)
                .mapToInt(AssessmentResultDO::getScore).average().orElse(score);
        classAvg = TeachingConvert.round1(classAvg);
        long lowCount = resultMapper.selectCount(new LambdaQueryWrapper<AssessmentResultDO>()
                .lt(AssessmentResultDO::getScore, 70));

        List<String> suggestions = List.of(
                "「" + weakest + "」是本次最薄弱环节，建议安排 15 分钟专项讲评并推送 5 道变式练习。",
                "第 " + firstWrongNo(items) + " 题错误集中在操作顺序，可结合流程图再次演示。",
                "对 " + lowCount + " 名低于 70 分的学生启动一对一辅导，48 小时内跟踪订正。");
        String timeSpent = Math.max(5, paper.getDuration() == null ? 18 : paper.getDuration() / 2 - 2)
                + " 分 " + (questions.size() * 37 % 60) + " 秒";

        AssessmentResultDO result = new AssessmentResultDO();
        result.setId(Ids.of("AR"));
        result.setPaperId(paper.getId());
        result.setScore(score);
        result.setEarned(earned);
        result.setTotal(total);
        result.setCorrectCount(correctCount);
        result.setAccuracy(items.isEmpty() ? 0.0 : TeachingConvert.round1(correctCount * 100.0 / items.size()));
        result.setLevel(level);
        result.setTimeSpent(timeSpent);
        result.setItemsJson(TeachingConvert.toJson(items));
        result.setErrorTypesJson(TeachingConvert.toJson(errorStats));
        result.setKnowledgeJson(TeachingConvert.toJson(knowledgeRows));
        result.setSuggestionsJson(TeachingConvert.toJson(suggestions));
        result.setClassAvg(classAvg);
        result.setBeatRate(0);
        result.setGradedAt(TeachingConvert.now());
        result.setCreator(actor);
        result.setUpdater(actor);
        resultMapper.insert(result);

        // 超过班级平均的比例：按全量批改结果排名实时计算
        long lower = resultMapper.selectCount(new LambdaQueryWrapper<AssessmentResultDO>()
                .le(AssessmentResultDO::getScore, score));
        long all = resultMapper.selectCount(null);
        int beatRate = all == 0 ? 0 : TeachingConvert.round0(lower * 100.0 / all);
        result.setBeatRate(beatRate);
        resultMapper.updateById(result);

        return new AssessmentGradeRespVO(paper.getId(), score, earned, total, correctCount,
                items.isEmpty() ? 0.0 : TeachingConvert.round1(correctCount * 100.0 / items.size()), level,
                timeSpent, items, errorStats, knowledgeRows, suggestions, classAvg, beatRate,
                result.getGradedAt());
    }

    /* --------------------------- 个性化学习路径 --------------------------- */

    /**
     * 查询学习路径列表，按创建时间与 ID 倒序。
     *
     * @return 学习路径列表
     */
    public List<LearningPathDO> findLearningPaths() {
        return pathMapper.selectList(new LambdaQueryWrapper<LearningPathDO>()
                .orderByDesc(LearningPathDO::getCreateTime)
                .orderByDesc(LearningPathDO::getId));
    }

    /**
     * 查询全部学习路径阶段，按阶段序号升序。
     *
     * @return 阶段列表
     */
    public List<LearningPathStageDO> findLearningPathStages() {
        return stageMapper.selectList(new LambdaQueryWrapper<LearningPathStageDO>()
                .orderByAsc(LearningPathStageDO::getStageIndex));
    }

    /**
     * 查询全部学习路径阶段。
     *
     * @return 阶段列表
     */
    public List<LearningPathStageDO> findAllLearningPathStages() {
        return stageMapper.selectList(null);
    }

    /**
     * 查询全部学员。
     *
     * @return 学员列表
     */
    public List<TeachingStudentDO> findStudents() {
        return studentMapper.selectList(null);
    }

    /**
     * 生成个性化学习路径并落库。
     *
     * @param req   路径参数
     * @param actor 操作人
     * @return 学习路径
     */
    public LearningPathPlanRespVO generatePath(LearningPathPlanReqVO req, String actor) {
        String learner = text(req == null ? null : req.learner(), "王雨辰");
        String target = text(req == null ? null : req.target(), "数控工艺员");
        TeachingStudentDO student = studentMapper.selectList(new LambdaQueryWrapper<TeachingStudentDO>()
                        .eq(TeachingStudentDO::getName, learner)).stream().findFirst().orElse(null);
        String className = text(req == null ? null : req.className(),
                student == null ? "数控 2302" : student.getClassName());
        int weeks = TeachingConvert.clamp(req == null || req.weeks() == null ? 8 : req.weeks(),
                MIN_WEEKS, MAX_WEEKS);
        double mastery = student == null || student.getMastery() == null ? 60.0 : student.getMastery();
        int progress = TeachingConvert.clamp(TeachingConvert.round0(mastery * 0.5), 10, 90);
        String generatedAt = TeachingConvert.now();

        List<LearningPathPlanRespVO.Stage> stages = List.of(
                stage(1, "基础补强", Math.max(1, weeks / 4), 100,
                        "补齐「数控编程」「机械制图」核心概念，掌握安全规范",
                        List.of("数控编程微课 6 讲", "机械制图识图训练", "安全规范情景测验"),
                        "单元测验 ≥ 70 分，规范测试满分"),
                stage(2, "核心技能", Math.max(2, weeks / 3), 60,
                        "能独立完成典型零件的工艺设计与程序编制",
                        List.of("G 代码专项训练", "刀具与参数选择实训", "仿真加工任务 6 个"),
                        "仿真加工连续 3 次合格"),
                stage(3, "项目实战", Math.max(1, weeks / 4), 0,
                        "在真实项目约束下完成工艺方案与质量检测",
                        List.of("企业案例：法兰盘加工", "质量检测与误差分析", "小组复盘与答辩"),
                        "项目评审 ≥ 80 分"),
                stage(4, "岗位冲刺", 1, 0,
                        "通过岗位模拟面试与综合实操考核",
                        List.of("岗位模拟面试", "综合实操考核", "简历与作品集辅导"),
                        "综合考核 ≥ 85 分并拿到岗位推荐"));
        List<LearningPathPlanRespVO.Milestone> milestones = new ArrayList<>();
        for (LearningPathPlanRespVO.Stage s : stages) {
            milestones.add(new LearningPathPlanRespVO.Milestone(s.name(), "第 " + s.startWeek() + " 周", s.checkpoint()));
        }
        int base = TeachingConvert.clamp(TeachingConvert.round0(mastery), 40, 95);
        LearningPathPlanRespVO.Radar radar = new LearningPathPlanRespVO.Radar(
                List.of("知识掌握", "实操技能", "问题解决", "安全规范", "协作沟通"),
                List.of(base, TeachingConvert.clamp(base - 6, 0, 100), TeachingConvert.clamp(base - 10, 0, 100),
                        TeachingConvert.clamp(base + 10, 0, 100), TeachingConvert.clamp(base + 4, 0, 100)));
        List<LearningPathPlanRespVO.Risk> risks = List.of(
                new LearningPathPlanRespVO.Risk("数控编程基础薄弱", "高",
                        "当前掌握度 " + TeachingConvert.round0(mastery) + " 分，建议前 2 周每天增加 20 分钟专项练习。"),
                new LearningPathPlanRespVO.Risk("实操练习时长不足", "中",
                        "本周车间练习仅 1.5 小时，低于路径要求的 3 小时。"));
        List<String> aiNotes = List.of(
                "路径按「基础 → 技能 → 项目 → 岗位」四阶段递进，每阶段设置可验证的检查点。",
                "若第 2 周测验仍未达标，系统会自动把核心技能阶段延长 1 周并调整资源。",
                "已为" + learner + "推送本周 3 个学习任务，完成后预计掌握度提升 6.2%。");

        LearningPathPlanRespVO vo = new LearningPathPlanRespVO(learner, className, target, weeks, progress,
                stages, milestones, radar, risks, aiNotes, generatedAt);

        LearningPathDO path = new LearningPathDO();
        path.setId(Ids.of("PATH"));
        path.setLearner(learner);
        path.setClassName(className);
        path.setTarget(target);
        path.setWeeks(weeks);
        path.setProgress(progress);
        path.setCoreAbility(coreAbility(target));
        path.setRadarJson(TeachingConvert.toJson(radar));
        path.setRisksJson(TeachingConvert.toJson(risks));
        path.setAiNotesJson(TeachingConvert.toJson(aiNotes));
        path.setGeneratedAt(generatedAt);
        path.setCreator(actor);
        path.setUpdater(actor);
        pathMapper.insert(path);

        for (LearningPathPlanRespVO.Stage s : stages) {
            LearningPathStageDO stage = new LearningPathStageDO();
            stage.setId(Ids.of("LPS"));
            stage.setPathId(path.getId());
            stage.setStageIndex(s.index());
            stage.setName(s.name());
            stage.setWeeks(s.weeks());
            stage.setStartWeek(s.startWeek());
            stage.setProgress(s.progress());
            stage.setGoal(s.goal());
            stage.setResourcesJson(TeachingConvert.toJson(s.resources()));
            stage.setCheckpoint(s.checkpoint());
            stage.setCreator(actor);
            stage.setUpdater(actor);
            stageMapper.insert(stage);
        }
        return vo;
    }

    /**
     * 构造学习路径阶段。
     *
     * @param index      阶段序号
     * @param name       阶段名
     * @param span       周数
     * @param progress   初始完成度
     * @param goal       阶段目标
     * @param resources  学习资源
     * @param checkpoint 检查点
     * @return 阶段 VO
     */
    private LearningPathPlanRespVO.Stage stage(int index, String name, int span, int progress,
                                               String goal, List<String> resources, String checkpoint) {
        int startWeek = index == 1 ? 1 : index * 2 - 1;
        return new LearningPathPlanRespVO.Stage(index, name, span, startWeek, progress, goal, resources, checkpoint);
    }

    /* -------------------------------- 规则 -------------------------------- */

    /**
     * 读取字符串参数，缺失或空白时返回默认值。
     *
     * @param value    参数值
     * @param fallback 默认值
     * @return 参数值
     */
    private static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    /**
     * 难度排序权重：基础 0、进阶 1、挑战 2。
     *
     * @param difficulty 难度
     * @return 权重
     */
    private static int difficultyWeight(String difficulty) {
        return switch (difficulty == null ? "" : difficulty) {
            case "基础" -> 0;
            case "进阶" -> 1;
            default -> 2;
        };
    }

    /**
     * 按知识点推断错因类型。
     *
     * @param knowledge 知识点
     * @return 错因类型
     */
    private static String errorType(String knowledge) {
        return switch (knowledge == null ? "" : knowledge) {
            case "数控编程", "机械制图" -> "概念混淆";
            case "电气控制", "液压传动" -> "原理理解偏差";
            case "故障诊断" -> "步骤遗漏";
            default -> "规范不熟";
        };
    }

    /**
     * 构造一个与正确答案不同的错误选项。
     *
     * @param question 题目
     * @return 错误答案；无选项时返回“（未作答）”
     */
    private static String wrongAnswer(AssessmentQuestionDO question) {
        List<String> options = TeachingConvert.readList(question.getOptionsJson(), String.class);
        String answer = question.getAnswer();
        if (options.size() >= 2 && answer != null) {
            for (String option : options) {
                if (!option.startsWith(answer)) {
                    return option;
                }
            }
        }
        return "（未作答）";
    }

    /**
     * 找到第一道错题的题号。
     *
     * @param items 逐题批改结果
     * @return 题号字符串
     */
    private static String firstWrongNo(List<AssessmentGradeRespVO.Item> items) {
        for (AssessmentGradeRespVO.Item item : items) {
            if (!Boolean.TRUE.equals(item.correct())) {
                return String.valueOf(item.no());
            }
        }
        return "1";
    }

    /**
     * 按课程 ID 返回默认教学主题。
     *
     * @param courseId 课程 ID
     * @return 默认主题
     */
    private static String defaultTopic(String courseId) {
        return switch (courseId) {
            case "plc" -> "电机正反转联锁控制";
            case "robot" -> "工具坐标系标定";
            case "child" -> "故事教学活动的提问设计";
            default -> "G02/G03 圆弧插补指令应用";
        };
    }

    /**
     * 按课程 ID 返回课程名称。
     *
     * @param courseId 课程 ID
     * @return 课程名
     */
    private static String courseName(String courseId) {
        return switch (courseId) {
            case "plc" -> "电气控制与 PLC";
            case "robot" -> "工业机器人示教";
            case "child" -> "学前儿童语言教育";
            default -> "数控编程与操作";
        };
    }

    /**
     * 按目标岗位返回核心能力描述。
     *
     * @param target 目标岗位
     * @return 核心能力
     */
    private static String coreAbility(String target) {
        return switch (target) {
            case "设备运维工程师" -> "点检保养 · 故障诊断 · 备件管理";
            case "电气自动化工程师" -> "PLC 编程 · 联锁设计 · 产线调试";
            case "幼儿教师" -> "活动设计 · 师幼互动 · 家园沟通";
            default -> "工艺规划 · 刀具选择 · 质量检测";
        };
    }
}
