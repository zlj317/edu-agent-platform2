package com.eduagent.module.teaching.config;

import com.eduagent.common.Ids;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateReqVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.AssessmentQuestionDO;
import com.eduagent.module.teaching.dal.dataobject.KnowledgePointRelationDO;
import com.eduagent.module.teaching.dal.dataobject.LessonPlanDO;
import com.eduagent.module.teaching.dal.dataobject.MasteryRecordDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingClassDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingCourseDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingKnowledgePointDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingStudentDO;
import com.eduagent.module.teaching.dal.dataobject.TrainingScenarioDO;
import com.eduagent.module.teaching.dal.dataobject.TrainingSessionDO;
import com.eduagent.module.teaching.dal.mapper.AssessmentPaperMapper;
import com.eduagent.module.teaching.dal.mapper.AssessmentQuestionMapper;
import com.eduagent.module.teaching.dal.mapper.AssessmentResultMapper;
import com.eduagent.module.teaching.dal.mapper.KnowledgePointRelationMapper;
import com.eduagent.module.teaching.dal.mapper.LearningPathMapper;
import com.eduagent.module.teaching.dal.mapper.LearningPathStageMapper;
import com.eduagent.module.teaching.dal.mapper.LessonPlanMapper;
import com.eduagent.module.teaching.dal.mapper.MasteryRecordMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingClassMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingCourseMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingKnowledgePointMapper;
import com.eduagent.module.teaching.dal.mapper.TeachingStudentMapper;
import com.eduagent.module.teaching.dal.mapper.TrainingScenarioMapper;
import com.eduagent.module.teaching.dal.mapper.TrainingSessionMapper;
import com.eduagent.module.teaching.enums.KnowledgePointTypeEnum;
import com.eduagent.module.teaching.enums.LessonPlanStatusEnum;
import com.eduagent.module.teaching.enums.TrainingDifficultyEnum;
import com.eduagent.module.teaching.manager.ContentManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 教学模块演示数据初始化器。
 *
 * <p>逐表检查为空才写入必要初始数据：课程、班级、学生、知识点、知识点关系、8 周掌握度快照、
 * 4 个实训场景、5 条历史实训记录与 20 道题库题目。教案、试卷、批改与学习路径通过
 * {@link ContentManager} 调用真实生成链路落库，确保与接口生成的数据结构一致。</p>
 *
 * <p>初始化完成后，接口中的所有统计（掌握度、预警、评分、正确率、路径进度）均从库中聚合，不再写死。</p>
 */
@Component
public class TeachingDataInitializer implements ApplicationRunner {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(TeachingDataInitializer.class);

    /** 掌握度快照周数。 */
    private static final int WEEKS = 8;

    /** 快照首周起始日期。 */
    private static final LocalDate FIRST_WEEK = LocalDate.of(2026, 10, 6);

    /** 课程 Mapper。 */
    private final TeachingCourseMapper courseMapper;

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

    /** 场景 Mapper。 */
    private final TrainingScenarioMapper scenarioMapper;

    /** 实训会话 Mapper。 */
    private final TrainingSessionMapper sessionMapper;

    /** 题库 Mapper。 */
    private final AssessmentQuestionMapper questionMapper;

    /** 试卷 Mapper。 */
    private final AssessmentPaperMapper paperMapper;

    /** 批改结果 Mapper。 */
    private final AssessmentResultMapper resultMapper;

    /** 教案 Mapper。 */
    private final LessonPlanMapper lessonPlanMapper;

    /** 路径 Mapper。 */
    private final LearningPathMapper pathMapper;

    /** 路径阶段 Mapper。 */
    private final LearningPathStageMapper stageMapper;

    /** 内容管理器。 */
    private final ContentManager contentManager;

    /**
     * 构造函数，注入 Mapper 与内容管理器。
     */
    public TeachingDataInitializer(TeachingCourseMapper courseMapper, TeachingClassMapper classMapper,
                                   TeachingStudentMapper studentMapper,
                                   TeachingKnowledgePointMapper knowledgePointMapper,
                                   KnowledgePointRelationMapper relationMapper,
                                   MasteryRecordMapper masteryRecordMapper,
                                   TrainingScenarioMapper scenarioMapper, TrainingSessionMapper sessionMapper,
                                   AssessmentQuestionMapper questionMapper, AssessmentPaperMapper paperMapper,
                                   AssessmentResultMapper resultMapper, LessonPlanMapper lessonPlanMapper,
                                   LearningPathMapper pathMapper, LearningPathStageMapper stageMapper,
                                   ContentManager contentManager) {
        this.courseMapper = courseMapper;
        this.classMapper = classMapper;
        this.studentMapper = studentMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.relationMapper = relationMapper;
        this.masteryRecordMapper = masteryRecordMapper;
        this.scenarioMapper = scenarioMapper;
        this.sessionMapper = sessionMapper;
        this.questionMapper = questionMapper;
        this.paperMapper = paperMapper;
        this.resultMapper = resultMapper;
        this.lessonPlanMapper = lessonPlanMapper;
        this.pathMapper = pathMapper;
        this.stageMapper = stageMapper;
        this.contentManager = contentManager;
    }

    /**
     * 执行初始化：逐表判空，仅补充缺失的初始数据。
     *
     * @param args 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isEmpty(courseMapper.selectCount(null))) {
            initCourses();
        }
        if (isEmpty(classMapper.selectCount(null))) {
            initClasses();
        }
        if (isEmpty(studentMapper.selectCount(null))) {
            initStudents();
        }
        if (isEmpty(knowledgePointMapper.selectCount(null))) {
            initKnowledgePoints();
        }
        if (isEmpty(relationMapper.selectCount(null))) {
            initRelations();
        }
        if (isEmpty(masteryRecordMapper.selectCount(null))) {
            initMastery();
        }
        if (isEmpty(scenarioMapper.selectCount(null))) {
            initScenarios();
        }
        if (isEmpty(sessionMapper.selectCount(null))) {
            initSessions();
        }
        if (isEmpty(questionMapper.selectCount(null))) {
            initQuestionBank();
        }
        // 教案、试卷与路径依赖以上基础数据，按需调用真实生成链路
        if (isEmpty(lessonPlanMapper.selectCount(null))) {
            seedLessons();
        }
        if (isEmpty(paperMapper.selectCount(null))) {
            seedPapers();
        }
        if (isEmpty(pathMapper.selectCount(null))) {
            seedPaths();
        }
        log.info("教学演示数据检查完成：班级 {}、学生 {}、知识点 {}、掌握度快照 {}、场景 {}、实训 {}、"
                        + "题库 {}、教案 {}、试卷 {}、批改 {}、路径 {}、阶段 {}",
                classMapper.selectCount(null), studentMapper.selectCount(null),
                knowledgePointMapper.selectCount(null), masteryRecordMapper.selectCount(null),
                scenarioMapper.selectCount(null), sessionMapper.selectCount(null),
                questionMapper.selectCount(null), lessonPlanMapper.selectCount(null),
                paperMapper.selectCount(null), resultMapper.selectCount(null),
                pathMapper.selectCount(null), stageMapper.selectCount(null));
    }

    /**
     * 判断计数是否为空。
     *
     * @param count 计数
     * @return 为空或零返回 true
     */
    private boolean isEmpty(Long count) {
        return count == null || count == 0;
    }

    /**
     * 写入 4 门课程。
     */
    private void initCourses() {
        course("nc", "数控编程与操作", "数控 2301 / 2302", 12, "G02/G03 圆弧插补、刀具补偿", 1);
        course("plc", "电气控制与 PLC", "电气 2302 / 机电 2301", 10, "梯形图、联锁与故障排查", 2);
        course("robot", "工业机器人示教", "机器人 2301", 9, "坐标系标定、轨迹规划", 3);
        course("child", "学前儿童语言教育", "学前 2301", 8, "活动设计、师幼互动", 4);
    }

    /**
     * 构造并写入课程。
     */
    private void course(String id, String name, String classes, int chapters, String focus, int sort) {
        TeachingCourseDO course = new TeachingCourseDO();
        course.setId(id);
        course.setName(name);
        course.setClasses(classes);
        course.setChapters(chapters);
        course.setFocus(focus);
        course.setSortOrder(sort);
        course.setCreator("system");
        course.setUpdater("system");
        courseMapper.insert(course);
    }

    /**
     * 写入 6 个班级。
     */
    private void initClasses() {
        clazz("C-01", "数控 2301", 42, "王珂", "数控车间 A", 1);
        clazz("C-02", "数控 2302", 40, "王珂", "数控车间 B", 2);
        clazz("C-03", "机电 2301", 45, "陈立", "机电实训室", 3);
        clazz("C-04", "机器人 2301", 38, "陈立", "智能制造实训室", 4);
        clazz("C-05", "电气 2302", 41, "沈舟", "电气实训中心", 5);
        clazz("C-06", "学前 2301", 36, "顾雯", "家园沟通实训室", 6);
    }

    /**
     * 构造并写入班级。
     */
    private void clazz(String id, String name, int students, String teacher, String room, int sort) {
        TeachingClassDO clazz = new TeachingClassDO();
        clazz.setId(id);
        clazz.setName(name);
        clazz.setGrade("2023 级");
        clazz.setStudentCount(students);
        clazz.setTeacher(teacher);
        clazz.setTerm("2025-2026-1");
        clazz.setRoom(room);
        clazz.setSortOrder(sort);
        clazz.setCreator("system");
        clazz.setUpdater("system");
        classMapper.insert(clazz);
    }

    /**
     * 写入 6 名代表性学生（预警与路径演示对象）。
     */
    private void initStudents() {
        student("S-01", "王雨辰", "C-02", "数控 2302", 61.0,
                "连续 2 次实训未达标，数控编程得分偏低", "2 天前", "数控工艺员");
        student("S-02", "李昊然", "C-05", "电气 2302", 64.0,
                "故障诊断耗时超均值 2.3 倍，存在安全规范漏项", "今天", "设备运维工程师");
        student("S-03", "陈思远", "C-03", "机电 2301", 69.0,
                "液压传动单元练习完成率 52%", "3 天前", "电气自动化工程师");
        student("S-04", "周可欣", "C-04", "机器人 2301", 72.0,
                "示教编程坐标换算错误频发", "1 天前", "设备运维工程师");
        student("S-05", "赵一鸣", "C-02", "数控 2302", 74.0,
                "近两周提问与练习时长下降 40%", "4 天前", "数控工艺员");
        student("S-06", "林晓彤", "C-06", "学前 2301", 88.0,
                "表现稳定", "3 天前", "幼儿教师");
    }

    /**
     * 构造并写入学生。
     */
    private void student(String id, String name, String classId, String className, double mastery,
                         String reason, String lastActive, String target) {
        TeachingStudentDO student = new TeachingStudentDO();
        student.setId(id);
        student.setName(name);
        student.setClassId(classId);
        student.setClassName(className);
        student.setMastery(mastery);
        student.setRiskReason(reason);
        student.setLastActive(lastActive);
        student.setTargetPosition(target);
        student.setCreator("system");
        student.setUpdater("system");
        studentMapper.insert(student);
    }

    /**
     * 写入知识点：12 个图谱节点 + 3 个仅参与热力图的知识点。
     */
    private void initKnowledgePoints() {
        point("n0", "数控加工工艺", KnowledgePointTypeEnum.COURSE, 50, 48, false, 0, true, 0);
        point("n1", "数控编程", KnowledgePointTypeEnum.UNIT, 24, 27, true, 1, true, 1);
        point("n2", "刀具与夹具", KnowledgePointTypeEnum.UNIT, 24, 71, false, 0, true, 2);
        point("n3", "故障诊断", KnowledgePointTypeEnum.UNIT, 77, 26, true, 4, true, 3);
        point("n4", "安全规范", KnowledgePointTypeEnum.UNIT, 78, 72, true, 5, true, 4);
        point("n5", "G 代码", KnowledgePointTypeEnum.SKILL, 8, 12, false, 0, true, 5);
        point("n6", "宏程序", KnowledgePointTypeEnum.SKILL, 9, 42, false, 0, true, 6);
        point("n7", "对刀操作", KnowledgePointTypeEnum.SKILL, 38, 8, false, 0, true, 7);
        point("n8", "报警排查", KnowledgePointTypeEnum.SKILL, 92, 12, false, 0, true, 8);
        point("n9", "急停处置", KnowledgePointTypeEnum.SKILL, 92, 48, false, 0, true, 9);
        point("n10", "主轴维护", KnowledgePointTypeEnum.SKILL, 92, 85, false, 0, true, 10);
        point("n11", "夹具校准", KnowledgePointTypeEnum.SKILL, 55, 90, false, 0, true, 11);
        point("kp-1", "机械制图", KnowledgePointTypeEnum.UNIT, 0, 0, true, 0, false, 0);
        point("kp-2", "电气控制", KnowledgePointTypeEnum.UNIT, 0, 0, true, 2, false, 0);
        point("kp-3", "液压传动", KnowledgePointTypeEnum.UNIT, 0, 0, true, 3, false, 0);
    }

    /**
     * 构造并写入知识点。
     */
    private void point(String id, String name, KnowledgePointTypeEnum type, double x, double y,
                       boolean heat, int heatOrder, boolean graph, int nodeOrder) {
        TeachingKnowledgePointDO point = new TeachingKnowledgePointDO();
        point.setId(id);
        point.setName(name);
        point.setNodeType(type.getCode());
        point.setPosX(x);
        point.setPosY(y);
        point.setHeatEnabled(heat ? 1 : 0);
        point.setHeatOrder(heatOrder);
        point.setGraphEnabled(graph ? 1 : 0);
        point.setNodeOrder(nodeOrder);
        point.setCreator("system");
        point.setUpdater("system");
        knowledgePointMapper.insert(point);
    }

    /**
     * 写入 14 条知识点关系。
     */
    private void initRelations() {
        relation("r0-1", "n0", "n1", "包含", 1);
        relation("r0-2", "n0", "n2", "包含", 2);
        relation("r0-3", "n0", "n3", "包含", 3);
        relation("r0-4", "n0", "n4", "包含", 4);
        relation("r1-5", "n1", "n5", "前置", 5);
        relation("r1-6", "n1", "n6", "前置", 6);
        relation("r2-7", "n2", "n7", "前置", 7);
        relation("r2-11", "n2", "n11", "前置", 8);
        relation("r3-8", "n3", "n8", "前置", 9);
        relation("r3-9", "n3", "n9", "关联", 10);
        relation("r4-9", "n4", "n9", "约束", 11);
        relation("r4-10", "n4", "n10", "关联", 12);
        relation("r5-7", "n5", "n7", "关联", 13);
        relation("r8-10", "n8", "n10", "关联", 14);
    }

    /**
     * 构造并写入知识点关系。
     */
    private void relation(String id, String source, String target, String label, int sort) {
        KnowledgePointRelationDO relation = new KnowledgePointRelationDO();
        relation.setId(id);
        relation.setSourceId(source);
        relation.setTargetId(target);
        relation.setRelationLabel(label);
        relation.setSortOrder(sort);
        relation.setCreator("system");
        relation.setUpdater("system");
        relationMapper.insert(relation);
    }

    /**
     * 写入 8 周 × 6 班级 × 6 知识点的掌握度快照。
     *
     * <p>生成规则：以班级基准分为中心，按知识点偏移与周增长递推，保证趋势、热力图与环比同源。</p>
     */
    private void initMastery() {
        String[] classIds = {"C-01", "C-02", "C-03", "C-04", "C-05", "C-06"};
        String[] classNames = {"数控 2301", "数控 2302", "机电 2301", "机器人 2301", "电气 2302", "学前 2301"};
        double[] bases = {86.2, 81.5, 78.9, 84.6, 76.4, 88.1};
        String[] pointIds = {"kp-1", "n1", "kp-2", "kp-3", "n3", "n4"};
        String[] pointNames = {"机械制图", "数控编程", "电气控制", "液压传动", "故障诊断", "安全规范"};
        double[] offsets = {5.0, 1.5, -3.0, -1.0, -6.0, 8.0};
        double[] growth = {1.1, 0.3, 1.2, 0.9, 0.5, 1.0};

        for (int c = 0; c < classIds.length; c++) {
            for (int p = 0; p < pointIds.length; p++) {
                double latest = bases[c] + offsets[p];
                for (int w = 1; w <= WEEKS; w++) {
                    LocalDate weekStart = FIRST_WEEK.plusWeeks(w - 1L);
                    // 越靠近当前周掌握度越高，growth 决定各知识点的斜率
                    double mastery = latest - (WEEKS - w) * growth[p];
                    mastery = Math.max(50.0, Math.min(99.0, mastery));
                    MasteryRecordDO record = new MasteryRecordDO();
                    record.setId(String.format("MR-%02d-%02d-%02d", c + 1, p + 1, w));
                    record.setWeekLabel(weekStart.toString().substring(5));
                    record.setWeekStart(weekStart);
                    record.setWeekIndex(w);
                    record.setClassId(classIds[c]);
                    record.setClassName(classNames[c]);
                    record.setKnowledgePointId(pointIds[p]);
                    record.setKnowledgePointName(pointNames[p]);
                    record.setMastery(TeachingConvert.round1(mastery));
                    record.setCreator("system");
                    record.setUpdater("system");
                    masteryRecordMapper.insert(record);
                }
            }
        }
    }

    /**
     * 写入 4 个实训场景。
     */
    private void initScenarios() {
        scenario("SC-01", "数控机床 AL.32 报警排故", "设备工程师", "数控车间",
                "一台立式加工中心在自动运行中触发 AL.32 报警，产线停滞。你需要与现场操作员配合完成排故并恢复生产。",
                TrainingDifficultyEnum.ADVANCED.getLabel(), 12, "故障诊断,安全规范,沟通协作",
                "操作员：师傅，机床突然停了，面板显示 AL.32，工件还在主轴里，现在怎么办？",
                List.of(step("先确认安全状态", "操作员：已按下急停，主轴完全停止，防护门已打开。", "你首先应该做什么？"),
                        step("读取报警与参数", "操作员：报警号 AL.32，伺服负载率 92%，X 轴有异响。", "接下来如何定位？"),
                        step("给出处置方案", "操作员：按你的方案处理，机床恢复待机。", "请说明处置步骤与复产确认项。")),
                List.of("安全规范", "故障诊断", "步骤完整性", "沟通表达"), 1);
        scenario("SC-02", "工业机器人示教编程", "机器人调试员", "智能制造实训室",
                "六轴机器人需要完成码垛轨迹示教，节拍要求 28 秒以内，且不能与围栏发生干涉。",
                TrainingDifficultyEnum.INTRO.getLabel(), 15, "示教编程,坐标变换,节拍优化",
                "工程师：新工位要上线码垛，你先示教一条安全、节拍达标的轨迹。",
                List.of(step("确认坐标系", "工程师：工具坐标系已标定，基坐标系需要你确认。", "如何确认坐标系？"),
                        step("示教关键点", "工程师：抓取点、抬升点、放置点已记录。", "如何保证轨迹不干涉？"),
                        step("优化节拍", "工程师：当前节拍 31 秒，还差 3 秒。", "给出提速方案。")),
                List.of("坐标变换", "轨迹规划", "节拍优化", "安全确认"), 2);
        scenario("SC-03", "电气控制柜故障排查", "电气维修工", "电气实训中心",
                "控制柜上电后接触器反复吸合，PLC 输入指示灯闪烁。请在保证安全的前提下完成排查。",
                TrainingDifficultyEnum.ADVANCED.getLabel(), 10, "电气识图,万用表测量,安全操作",
                "班组长：柜子一直哒哒响，你先看看是什么问题，注意安全。",
                List.of(step("断电验电", "班组长：总电源已断开并挂牌。", "开始排查前还需要做什么？"),
                        step("检查控制回路", "班组长：控制变压器输出电压 24V 正常。", "下一步测量哪里？"),
                        step("定位并修复", "班组长：找到松动端子，已重新压接。", "如何验证修复有效？")),
                List.of("安全操作", "电气识图", "测量规范", "排故效率"), 3);
        scenario("SC-04", "家园沟通 · 幼儿冲突处理", "幼儿园教师", "家园沟通实训室",
                "两名幼儿在区域活动中发生推搡，家长情绪激动来到园所。请用专业、共情的方式完成沟通。",
                TrainingDifficultyEnum.INTRO.getLabel(), 8, "共情沟通,事实陈述,方案共建",
                "家长：我家孩子脸上有抓痕，你们老师是怎么看孩子的？今天必须给我一个说法。",
                List.of(step("共情与安抚", "家长：我也不是不讲理，就是心疼孩子。", "如何回应家长情绪？"),
                        step("陈述事实", "家长：那到底是谁先动的手？", "如何客观说明经过？"),
                        step("共建方案", "家长：那以后怎么避免？", "给出可执行的改进措施。")),
                List.of("共情沟通", "事实陈述", "方案共建", "专业表达"), 4);
    }

    /**
     * 构造并写入实训场景。
     */
    private void scenario(String id, String title, String role, String scene, String background,
                          String difficulty, int minutes, String skills, String opening,
                          List<TrainingSessionSeedStep> steps, List<String> rubric, int sort) {
        TrainingScenarioDO scenario = new TrainingScenarioDO();
        scenario.setId(id);
        scenario.setTitle(title);
        scenario.setRoleName(role);
        scenario.setScene(scene);
        scenario.setBackground(background);
        scenario.setDifficulty(difficulty);
        scenario.setMinutes(minutes);
        scenario.setSkills(skills);
        scenario.setOpening(opening);
        scenario.setStepsJson(TeachingConvert.toJson(steps));
        // 评分维度按数量均分 100 分，与旧版 4 维度 × 25 分一致
        List<SessionRubricDimension> dimensions = new ArrayList<>();
        for (String label : rubric) {
            dimensions.add(new SessionRubricDimension(label, 100 / rubric.size()));
        }
        scenario.setRubricJson(TeachingConvert.toJson(new SessionRubric(dimensions)));
        scenario.setSortOrder(sort);
        scenario.setCreator("system");
        scenario.setUpdater("system");
        scenarioMapper.insert(scenario);
    }

    /**
     * 构造一步对话。
     */
    private TrainingSessionSeedStep step(String title, String reply, String prompt) {
        return new TrainingSessionSeedStep(title, reply, prompt);
    }

    /**
     * 写入 5 条历史实训记录。
     */
    private void initSessions() {
        session("TS-01", "SC-01", "数控机床 AL.32 报警排故", "王雨辰", "数控 2302", 88,
                LocalDateTime.of(2026, 11, 27, 10, 0));
        session("TS-02", "SC-02", "工业机器人示教编程", "周可欣", "机器人 2301", 84,
                LocalDateTime.of(2026, 11, 25, 15, 0));
        session("TS-03", "SC-03", "电气控制柜故障排查", "李昊然", "电气 2302", 71,
                LocalDateTime.of(2026, 11, 22, 9, 30));
        session("TS-04", "SC-04", "家园沟通 · 幼儿冲突处理", "林晓彤", "学前 2301", 93,
                LocalDateTime.of(2026, 11, 20, 14, 0));
        session("TS-05", "SC-01", "数控机床 AL.32 报警排故", "赵一鸣", "数控 2302", 79,
                LocalDateTime.of(2026, 11, 18, 16, 0));
    }

    /**
     * 构造并写入历史实训记录。
     */
    private void session(String id, String scenarioId, String title, String student, String className,
                         int score, LocalDateTime evaluatedAt) {
        TrainingSessionDO session = new TrainingSessionDO();
        session.setId(id);
        session.setScenarioId(scenarioId);
        session.setScenarioTitle(title);
        session.setStudentName(student);
        session.setClassName(className);
        session.setScore(score);
        session.setLevel(score >= 90 ? "优秀" : score >= 80 ? "良好" : score >= 70 ? "合格" : "待提升");
        session.setPassFlag(score >= 75 ? 1 : 0);
        session.setRoundCount(3);
        session.setDimensionsJson("[]");
        session.setStrengthsJson("[]");
        session.setImprovementsJson("[]");
        session.setSuggestion("建议再完成 2 次同类场景陪练，并复习标准作业手册。");
        session.setEvaluatedAt(evaluatedAt.format(TeachingConvert.TS));
        session.setCreateTime(evaluatedAt);
        session.setUpdateTime(evaluatedAt);
        session.setCreator("system");
        session.setUpdater("system");
        sessionMapper.insert(session);
    }

    /**
     * 写入 20 道题库题目（paper_id 为空表示题库）。
     */
    private void initQuestionBank() {
        bank("单选", "数控编程", "基础", 5, "G02 指令用于哪种插补？",
                List.of("A. 直线插补", "B. 顺时针圆弧插补", "C. 逆时针圆弧插补", "D. 暂停"), "B",
                "G02 为顺时针圆弧插补，G03 为逆时针圆弧插补。");
        bank("单选", "数控编程", "基础", 5, "刀具半径补偿指令是？",
                List.of("A. G40", "B. G41", "C. G43", "D. G49"), "B",
                "G41 为左刀补，G42 为右刀补，G40 取消补偿。");
        bank("判断", "数控编程", "基础", 4, "圆弧插补时 I、J 表示圆心相对起点的增量坐标。",
                List.of("A. 正确", "B. 错误"), "A", "I、J 分别为圆心相对起点在 X、Y 方向的增量。");
        bank("单选", "数控编程", "进阶", 6, "加工铝合金薄壁件时，优先采取的措施是？",
                List.of("A. 提高进给速度", "B. 减小切削深度并提高转速", "C. 增大刀具半径", "D. 取消冷却"), "B",
                "薄壁件易变形，应采用小切深、高转速并配合冷却。");
        bank("简答", "数控编程", "挑战", 10, "简述刀具补偿在首件试切中的验证步骤。",
                List.of(), "对刀→输入补偿值→空运行→单段试切→测量→修正补偿",
                "需覆盖对刀、补偿输入、空运行、试切测量与修正五个环节。");
        bank("单选", "机械制图", "基础", 5, "三视图中，主视图反映物体的哪些方位关系？",
                List.of("A. 长与宽", "B. 长与高", "C. 宽与高", "D. 仅长度"), "B",
                "主视图反映长和高，俯视图反映长和宽，左视图反映宽和高。");
        bank("判断", "机械制图", "基础", 4, "尺寸标注中，Φ 表示半径。",
                List.of("A. 正确", "B. 错误"), "B", "Φ 表示直径，R 表示半径。");
        bank("单选", "机械制图", "进阶", 6, "剖视图的主要作用是？",
                List.of("A. 表达外部形状", "B. 表达内部结构", "C. 表达装配关系", "D. 表达尺寸公差"), "B",
                "剖视图用于清晰表达零件内部不可见结构。");
        bank("单选", "电气控制", "基础", 5, "三相异步电动机正反转控制中，必须设置什么保护？",
                List.of("A. 互锁", "B. 自锁", "C. 点动", "D. 降压"), "A",
                "正反转回路必须设置互锁，防止主回路短路。");
        bank("判断", "电气控制", "基础", 4, "热继电器用于电动机的短路保护。",
                List.of("A. 正确", "B. 错误"), "B", "热继电器用于过载保护，短路保护由熔断器或断路器承担。");
        bank("单选", "电气控制", "进阶", 6, "PLC 梯形图中，串联常开触点实现的是？",
                List.of("A. 逻辑或", "B. 逻辑与", "C. 逻辑非", "D. 自保持"), "B",
                "串联常开触点对应逻辑与，并联对应逻辑或。");
        bank("简答", "电气控制", "挑战", 10, "说明电机正反转回路中双重互锁的组成与作用。",
                List.of(), "接触器常闭触点互锁 + 按钮常闭触点互锁",
                "双重互锁同时从控制回路与操作层面避免正反转同时吸合。");
        bank("单选", "液压传动", "基础", 5, "液压系统中，溢流阀的主要作用是？",
                List.of("A. 调节流量", "B. 限定系统最高压力", "C. 过滤油液", "D. 冷却油液"), "B",
                "溢流阀用于溢流稳压与过载保护，限定系统最高压力。");
        bank("判断", "液压传动", "进阶", 5, "液压缸爬行的常见原因之一是系统内混入空气。",
                List.of("A. 正确", "B. 错误"), "A", "混入空气会导致压力波动与爬行，需要排气并检查密封。");
        bank("单选", "故障诊断", "基础", 5, "设备出现异常噪音时，第一步应当？",
                List.of("A. 立即拆解", "B. 断电并确认安全后记录现象", "C. 加大负载观察", "D. 忽略继续运行"), "B",
                "先断电确认安全，再记录现象并按流程排查。");
        bank("单选", "故障诊断", "进阶", 6, "排查电气故障时，万用表电压档应如何接入？",
                List.of("A. 串联", "B. 并联", "C. 任意", "D. 断开回路"), "B",
                "测量电压需并联接入被测两点，测量电流才串联。");
        bank("简答", "故障诊断", "挑战", 10, "简述数控设备报警后的标准化处置流程。",
                List.of(), "停机断电→记录报警号→查阅手册→排查原因→复位试运行→记录归档",
                "强调安全确认、报警记录、按手册排查与复产确认。");
        bank("单选", "安全规范", "基础", 5, "进入实训车间必须佩戴的防护用品是？",
                List.of("A. 安全帽与防护鞋", "B. 手套", "C. 围巾", "D. 耳机"), "A",
                "车间需佩戴安全帽与防护鞋，旋转设备旁禁止戴手套与围巾。");
        bank("判断", "安全规范", "基础", 4, "设备维修时可以不断电直接操作。",
                List.of("A. 正确", "B. 错误"), "B", "维修必须断电验电并挂牌上锁，严禁带电操作。");
        bank("多选", "安全规范", "进阶", 6, "设备复产前需要确认的项包括？",
                List.of("A. 防护装置复位", "B. 试运行观察", "C. 清理现场", "D. 直接满负荷生产"), "ABC",
                "复产前需确认防护复位、试运行观察并清理现场，禁止直接满负荷。");
    }

    /**
     * 构造并写入题库题目。
     */
    private void bank(String type, String knowledge, String difficulty, int score, String stem,
                      List<String> options, String answer, String analysis) {
        AssessmentQuestionDO question = new AssessmentQuestionDO();
        question.setId(Ids.of("QB"));
        question.setPaperId(null);
        question.setQuestionType(type);
        question.setKnowledge(knowledge);
        question.setDifficulty(difficulty);
        question.setScore(score);
        question.setStem(stem);
        question.setOptionsJson(TeachingConvert.toJson(options));
        question.setAnswer(answer);
        question.setAnalysis(analysis);
        question.setCreator("system");
        question.setUpdater("system");
        questionMapper.insert(question);
    }

    /**
     * 通过真实生成链路写入 3 份教案（2 份已采用、1 份待确认）。
     */
    private void seedLessons() {
        contentManager.generateLesson(new LessonGenerateReqVO("nc", "圆弧插补指令应用", "integrated",
                "数控 2302", 90, "G02/G03 圆弧插补与刀具补偿"), "system",
                LessonPlanStatusEnum.ADOPTED.getLabel());
        contentManager.generateLesson(new LessonGenerateReqVO("plc", "电机正反转联锁控制", "task",
                "电气 2302", 45, "联锁逻辑与安全操作"), "system",
                LessonPlanStatusEnum.ADOPTED.getLabel());
        contentManager.generateLesson(new LessonGenerateReqVO("robot", "工具坐标系标定", "project",
                "机器人 2301", 135, "坐标系标定与轨迹规划"), "system",
                LessonPlanStatusEnum.PENDING.getLabel());
    }

    /**
     * 通过真实组卷与批改链路写入 3 份试卷（前 2 份已批改，第 3 份待讲评）。
     */
    private void seedPapers() {
        AssessmentPaperRespVO first = contentManager.generatePaper(
                new AssessmentPaperReqVO(List.of("数控编程", "机械制图"), 20, 45, "均衡"), "system");
        contentManager.grade(new AssessmentGradeReqVO(first.paperId(), null, null, null, null), "system");

        AssessmentPaperRespVO second = contentManager.generatePaper(
                new AssessmentPaperReqVO(List.of("电气控制"), 15, 45, "基础为主"), "system");
        contentManager.grade(new AssessmentGradeReqVO(second.paperId(), null, null, null, null), "system");

        // 第三份保持待讲评，用于展示“待讲评”指标
        contentManager.generatePaper(new AssessmentPaperReqVO(List.of("故障诊断", "安全规范"), 12, 60, "挑战为主"),
                "system");
    }

    /**
     * 为 6 名学员生成初始学习路径。
     */
    private void seedPaths() {
        contentManager.generatePath(new LearningPathPlanReqVO("王雨辰", "数控工艺员", "数控 2302", 8), "system");
        contentManager.generatePath(new LearningPathPlanReqVO("李昊然", "设备运维工程师", "电气 2302", 10), "system");
        contentManager.generatePath(new LearningPathPlanReqVO("陈思远", "电气自动化工程师", "机电 2301", 12), "system");
        contentManager.generatePath(new LearningPathPlanReqVO("周可欣", "设备运维工程师", "机器人 2301", 10), "system");
        contentManager.generatePath(new LearningPathPlanReqVO("赵一鸣", "数控工艺员", "数控 2302", 8), "system");
        contentManager.generatePath(new LearningPathPlanReqVO("林晓彤", "幼儿教师", "学前 2301", 6), "system");
    }

    /**
     * 初始化用分步对话结构（与接口 VO 字段一致，避免依赖 Controller 包）。
     *
     * @param title  步骤标题
     * @param reply  对方回复
     * @param prompt 提问
     */
    private record TrainingSessionSeedStep(String title, String reply, String prompt) {
    }

    /**
     * 初始化用评分量表结构。
     *
     * @param dimensions 维度
     */
    private record SessionRubric(List<SessionRubricDimension> dimensions) {
    }

    /**
     * 初始化用量表维度。
     *
     * @param label  维度名
     * @param weight 权重
     */
    private record SessionRubricDimension(String label, Integer weight) {
    }
}
