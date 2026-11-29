package com.eduagent.kernel.teaching;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 教学创作域服务：智能备课、智能组卷与批改、个性化学习路径。
 * 演示数据贴合职业教育与 K12 场景，真实环境可对接教务系统与题库。
 * <p>
 * 在平台中的位置：教学创作控制台的数据与业务实现，不依赖外部端口，全部为内存数据与规则生成。
 * 关键规则：组卷时知识点覆盖优先、难度梯度递进；试卷存入内存以便批改时按 ID 复用；
 * 批改采用“约每 6 题错 1 题”的确定性模拟；学习路径按“基础 → 技能 → 项目 → 岗位”四阶段推进。
 */
@Service
public class TeachingStudioService {

    /** 试卷序号：从 2300 开始自增，生成形如 PAPER-2301 的 ID。 */
    private final AtomicInteger paperSeq = new AtomicInteger(2300);
    /** 已生成试卷存储：试卷 ID → 试卷内容（含题目与答案），供批改时复用。 */
    private final Map<String, Map<String, Object>> paperStore = new ConcurrentHashMap<>();

    /* ------------------------------ 智能备课 ------------------------------ */

    /**
     * 备课工作台首屏数据：可选课程、教学模板、统计与最近备课记录。
     *
     * @return 工作台数据
     */
    public Map<String, Object> lessonWorkspace() {
        Map<String, Object> data = new LinkedHashMap<>();
        // 课程：chapters 为章节数，focus 为当前教学重点
        data.put("courses", List.of(
                course("nc", "数控编程与操作", "数控 2301 / 2302", 12, "G02/G03 圆弧插补、刀具补偿"),
                course("plc", "电气控制与 PLC", "电气 2302 / 机电 2301", 10, "梯形图、联锁与故障排查"),
                course("robot", "工业机器人示教", "机器人 2301", 9, "坐标系标定、轨迹规划"),
                course("child", "学前儿童语言教育", "学前 2301", 8, "活动设计、师幼互动")
        ));
        // 模板：minutes 为建议课时（分钟），tag / tone 供前端标签样式使用
        data.put("templates", List.of(
                template("integrated", "理实一体化", "理论与实操交替推进，适配实训车间", "车间", 90, "brand"),
                template("project", "项目式教学", "以真实项目贯穿，任务拆解驱动", "项目", 135, "violet"),
                template("task", "任务驱动", "短任务快反馈，适合技能点突破", "任务", 45, "cyan"),
                template("review", "复习提升", "错题与薄弱点驱动，快速查漏补缺", "复习", 45, "amber")
        ));
        // 统计：plans 累计教案数，adoptionRate 采用率（%）
        data.put("stats", of("plans", 126, "weekPlans", 18, "avgMinutes", 11, "adoptionRate", 86.4, "resources", 412));
        // 最近备课记录：status 为“已采用 / 待确认”
        data.put("recent", List.of(
                of("title", "数控编程 · 圆弧插补指令应用", "template", "理实一体化", "class", "数控 2302", "time", "今天 09:20", "status", "已采用"),
                of("title", "PLC · 电机正反转联锁控制", "template", "任务驱动", "class", "电气 2302", "time", "昨天 16:40", "status", "已采用"),
                of("title", "工业机器人 · 工具坐标系标定", "template", "项目式教学", "class", "机器人 2301", "time", "11-26 14:05", "status", "待确认")
        ));
        return data;
    }

    /**
     * 生成一份教案：教学目标、重难点、课时阶段、分层任务、资源、板书与作业。
     *
     * @param body 请求体（course / topic / template / className / minutes / focus）
     * @return 教案结构
     */
    public Map<String, Object> generateLesson(Map<String, Object> body) {
        // 逐个字段取请求值，缺失时回落默认值
        String courseId = text(body, "course", "nc");
        String topic = text(body, "topic", defaultTopic(courseId));
        String template = text(body, "template", "integrated");
        String className = text(body, "className", "数控 2302");
        int minutes = intValue(body, "minutes", 90);
        String courseName = courseName(courseId);
        String focus = text(body, "focus", "薄弱知识点与实操规范");

        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("title", courseName + " · " + topic);
        plan.put("template", templateName(template));
        plan.put("className", className);
        plan.put("minutes", minutes);
        plan.put("course", courseName);
        plan.put("topic", topic);
        plan.put("focus", focus);
        plan.put("generatedAt", now());
        // 教学目标：知识 / 技能 / 素养三维，技能时长按总课时 1/6 估算
        plan.put("objectives", List.of(
                "知识目标：能说明" + topic + "的核心概念、适用条件与安全要求，正确率不低于 85%。",
                "技能目标：能在" + Math.max(10, minutes / 6) + " 分钟内独立完成" + topic + "的规范操作，并通过互检。",
                "素养目标：形成先确认后操作、记录可追溯的职业习惯，主动参与小组复盘。"
        ));
        plan.put("keyPoints", List.of(
                topic + "的标准操作流程与关键参数",
                "操作前后设备状态的确认与记录",
                "常见异常现象的识别与上报路径"
        ));
        plan.put("difficulties", List.of(
                "参数设置与工艺条件的匹配关系",
                "异常发生时的排查顺序与安全边界",
                "从单项操作迁移到综合任务的能力"
        ));
        // 课时阶段：各阶段时长按总课时比例拆分，并用 Math.max 保证最小可用时长
        plan.put("phases", List.of(
                phase("情境导入", Math.max(5, minutes / 12), List.of("播放车间真实案例视频，抛出问题：" + topic + "失误会带来什么后果？", "发布任务单与评价量表，明确本课产出"), "AI 生成情境与追问"),
                phase("知识建构", Math.max(10, minutes / 5), List.of("结合三维动画讲解" + topic + "原理与参数", "对比正确/错误案例，提炼操作要点", "随堂 3 题快测，实时查看正确率"), "AI 依据学情推送分层讲解"),
                phase("示范与模仿", Math.max(15, minutes / 3), List.of("教师完整示范并口述关键步骤", "学生分组复述流程，组内互检", "教师针对高频错误二次示范"), "AI 识别操作要点遗漏并提示"),
                phase("分层实操", Math.max(15, minutes / 3), List.of("基础组：跟随引导单完成标准任务", "进阶组：增加参数变化与异常处理", "挑战组：自主设计工艺并说明依据"), "AI 分组下发任务与资源"),
                phase("复盘评价", Math.max(5, minutes / 10), List.of("展示 2 组作品，按量表互评", "AI 汇总共性问题并生成补救练习", "布置课后拓展与安全提醒"), "AI 生成课堂报告与作业")
        ));
        // 分层任务：基础 / 进阶 / 挑战三档，资源与评价标准各不相同
        plan.put("layers", List.of(
                layer("基础", "标准任务：按引导单完成" + topic, "提供步骤卡与参数表，允许查阅手册", List.of("操作引导单", "参数速查表")),
                layer("进阶", "变式任务：更换工况并调整参数", "给出 2 组工况数据，要求说明调整依据", List.of("工况数据表", "对比案例")),
                layer("挑战", "综合任务：设计工艺并处理突发异常", "只给目标与约束，需自行规划并接受答辩", List.of("任务书", "评价量表"))
        ));
        // 配套资源与板书设计
        plan.put("resources", List.of(
                resource("课件", courseName + " · " + topic + " 微课", "6 分 20 秒 · 含三维演示"),
                resource("动画", topic + " 原理交互演示", "可拖拽参数观察结果"),
                resource("题库", "针对" + topic + "的 12 道分层练习", "基础 6 / 进阶 4 / 挑战 2"),
                resource("案例", "车间真实失误案例复盘", "含处置记录与改进措施")
        ));
        plan.put("board", List.of(
                of("title", "主板书", "items", List.of("流程：确认 → 设置 → 执行 → 复检 → 记录", "关键参数：按工况匹配，禁止经验套用", "安全：断电验电、双人确认")),
                of("title", "副板书", "items", List.of("高频错误：顺序颠倒 / 参数越界 / 记录缺失", "今日任务：基础 · 进阶 · 挑战"))
        ));
        plan.put("homework", List.of(
                "完成" + topic + "分层练习（基础必做，进阶选做）",
                "拍摄一段 60 秒操作复盘视频，口述关键步骤与安全确认",
                "预习下一任务，提交 1 个你最想弄清的问题"
        ));
        // AI 备课提示：基于学情的预测与建议（演示文案）
        plan.put("aiNotes", List.of(
                "本节课预计 6 名学生会在参数匹配环节出现困难，已准备对比案例。",
                "建议实操环节将动手快的学生安排为组内互检员，提升整体达标率。",
                "课后 48 小时内推送 5 道针对性练习，可覆盖本节课 82% 的薄弱点。"
        ));
        return plan;
    }

    /* --------------------------- 智能组卷与批改 --------------------------- */

    /**
     * 组卷工作台首屏数据：KPI、知识点覆盖、难度配比与最近试卷。
     *
     * @return 工作台数据
     */
    public Map<String, Object> assessmentWorkspace() {
        Map<String, Object> data = new LinkedHashMap<>();
        // KPI：tone 为 up / warn，区分正向指标与需关注指标
        data.put("kpis", List.of(
                kpi("题库题目", "3,268", "道", "+124 本月", "up"),
                kpi("本月组卷", "86", "份", "+18 较上月", "up"),
                kpi("自动批改", "1,942", "份", "准确率 98.6%", "up"),
                kpi("待讲评", "7", "份", "2 份高错率", "warn")
        ));
        // 知识点分布：questions 为题库量，mastery 为平均掌握度（%）
        data.put("knowledgePoints", List.of(
                of("name", "数控编程", "questions", 642, "mastery", 74),
                of("name", "机械制图", "questions", 518, "mastery", 86),
                of("name", "电气控制", "questions", 596, "mastery", 83),
                of("name", "液压传动", "questions", 448, "mastery", 78),
                of("name", "故障诊断", "questions", 524, "mastery", 71),
                of("name", "安全规范", "questions", 540, "mastery", 91)
        ));
        // 难度配比：基础 50% / 进阶 35% / 挑战 15%，合计 100
        data.put("difficulties", List.of(
                of("name", "基础", "ratio", 50, "color", "brand"),
                of("name", "进阶", "ratio", 35, "color", "violet"),
                of("name", "挑战", "ratio", 15, "color", "amber")
        ));
        // 最近试卷：avg 为平均分，status 区分已批改 / 待讲评
        data.put("recent", List.of(
                of("name", "数控 2302 · 圆弧插补单元测", "count", 20, "avg", 81.4, "time", "今天 10:12", "status", "已批改"),
                of("name", "电气 2302 · 电机控制周测", "count", 15, "avg", 76.8, "time", "昨天 15:30", "status", "已批改"),
                of("name", "机器人 2301 · 坐标系标定摸底", "count", 12, "avg", 84.2, "time", "11-26 09:05", "status", "待讲评")
        ));
        data.put("stats", of("bank", 3268, "papers", 86, "graded", 1942, "accuracy", 98.6));
        return data;
    }

    /**
     * 智能组卷：按知识点覆盖优先、难度排序后取前 N 题，生成试卷、答案卡与题型蓝图。
     *
     * @param body 请求体（knowledge 知识点列表、count 题量、duration 时长、difficulty 难度取向）
     * @return 试卷结构（不含答案与解析）
     */
    public Map<String, Object> generatePaper(Map<String, Object> body) {
        List<String> knowledge = strings(body, "knowledge");
        // 题量夹在 5~20 之间，默认 12 题
        int count = Math.max(5, Math.min(20, intValue(body, "count", 12)));
        int duration = intValue(body, "duration", 45);
        String difficulty = text(body, "difficulty", "均衡");

        List<Map<String, Object>> pool = new ArrayList<>(QUESTION_BANK);
        // 知识点优先：把命中知识点的题前置，其余题目作为补充保留
        if (!knowledge.isEmpty()) {
            List<Map<String, Object>> preferred = pool.stream()
                    .filter(q -> knowledge.contains(String.valueOf(q.get("knowledge"))))
                    .toList();
            List<Map<String, Object>> rest = pool.stream()
                    .filter(q -> !knowledge.contains(String.valueOf(q.get("knowledge"))))
                    .toList();
            pool = new ArrayList<>(preferred);
            pool.addAll(rest);
        }
        Comparator<Map<String, Object>> byDifficulty = Comparator.comparingInt(q -> difficultyWeight(String.valueOf(q.get("difficulty"))));
        // 难度取向：基础为主升序、挑战为主降序、均衡保持原顺序
        if ("基础为主".equals(difficulty)) {
            pool.sort(byDifficulty);
        } else if ("挑战为主".equals(difficulty)) {
            pool.sort(byDifficulty.reversed());
        }
        // 截取前 count 题，题库不足时以实际数量为准
        List<Map<String, Object>> picked = new ArrayList<>(pool.subList(0, Math.min(count, pool.size())));

        // 组装学生视图：去掉答案与解析，单独生成答案卡；同时累计总分
        List<Map<String, Object>> questions = new ArrayList<>();
        Map<String, String> answerKey = new LinkedHashMap<>();
        int totalScore = 0;
        for (int i = 0; i < picked.size(); i++) {
            Map<String, Object> q = picked.get(i);
            int score = intValue(q, "score", 5);
            totalScore += score;
            Map<String, Object> view = new LinkedHashMap<>(q);
            view.put("no", i + 1);
            view.remove("answer");
            view.remove("analysis");
            questions.add(view);
            answerKey.put(String.valueOf(i + 1), String.valueOf(q.get("answer")));
        }

        // 题型蓝图：按题型统计题数与总分
        Map<String, Integer> blueprint = new LinkedHashMap<>();
        for (Map<String, Object> q : picked) {
            blueprint.merge(String.valueOf(q.get("type")), 1, Integer::sum);
        }
        List<Map<String, Object>> blueprintList = new ArrayList<>();
        blueprint.forEach((type, num) -> blueprintList.add(of("type", type, "count", num,
                "score", picked.stream().filter(q -> type.equals(q.get("type")))
                        .mapToInt(q -> intValue(q, "score", 5)).sum())));

        // 试卷入内存存储，键为 PAPER-n，供后续批改复用
        String paperId = "PAPER-" + paperSeq.incrementAndGet();
        Map<String, Object> paper = new LinkedHashMap<>();
        paper.put("questions", picked);
        paper.put("answerKey", answerKey);
        paperStore.put(paperId, paper);

        // 覆盖知识点：去重后按首次出现顺序输出
        List<String> covered = new ArrayList<>();
        for (Map<String, Object> q : picked) {
            String k = String.valueOf(q.get("knowledge"));
            if (!covered.contains(k)) covered.add(k);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paperId", paperId);
        result.put("title", (knowledge.isEmpty() ? "综合能力" : String.join(" / ", knowledge)) + " · 智能组卷");
        result.put("count", questions.size());
        result.put("totalScore", totalScore);
        result.put("duration", duration);
        result.put("difficulty", difficulty);
        result.put("coveredKnowledge", covered);
        result.put("blueprint", blueprintList);
        result.put("questions", questions);
        result.put("generatedAt", now());
        result.put("tips", List.of(
                "试卷按知识点覆盖优先、难度梯度递进生成，可直接导出 Word 或推送至班级。",
                "建议将挑战题作为选做，避免基础薄弱学生产生挫败感。"
        ));
        return result;
    }

    /**
     * 批改试卷：按试卷现有题目模拟作答与判分，输出得分、等级、错因、知识点掌握与讲评建议。
     *
     * @param body 请求体（paperId 试卷 ID；缺失或不存在时现场生成一份新卷）
     * @return 批改结果
     */
    public Map<String, Object> grade(Map<String, Object> body) {
        String paperId = text(body, "paperId", "");
        Map<String, Object> paper = paperStore.get(paperId);
        // 试卷不存在时现场组卷，保证批改链路可用
        if (paper == null) {
            Map<String, Object> generated = generatePaper(body);
            paperId = String.valueOf(generated.get("paperId"));
            paper = paperStore.get(paperId);
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> questions = (List<Map<String, Object>>) paper.get("questions");

        List<Map<String, Object>> items = new ArrayList<>();
        // errorTypes 收集本轮出现的错因类型；knowledgeStat 记录知识点 [答对数, 总数]
        List<String> errorTypes = new ArrayList<>();
        Map<String, int[]> knowledgeStat = new LinkedHashMap<>();
        int earned = 0;
        int total = 0;
        int correctCount = 0;
        for (int i = 0; i < questions.size(); i++) {
            Map<String, Object> q = questions.get(i);
            int score = intValue(q, "score", 5);
            total += score;
            // 演示批改：约每 6 题错 1 题，贴近真实作答分布
            boolean correct = i % 6 != 3;
            String knowledge = String.valueOf(q.get("knowledge"));
            int[] stat = knowledgeStat.computeIfAbsent(knowledge, k -> new int[2]);
            stat[1]++;
            if (correct) {
                earned += score;
                correctCount++;
                // stat[0] 为答对数
                stat[0]++;
            } else {
                // 错题记录错误类型，同类型只保留一次
                String type = errorType(knowledge);
                if (!errorTypes.contains(type)) errorTypes.add(type);
            }
            // 逐题视图：含正确答案、学生答案（答错时取一个错误选项）与解析
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("no", i + 1);
            item.put("type", q.get("type"));
            item.put("knowledge", knowledge);
            item.put("stem", q.get("stem"));
            item.put("correct", correct);
            item.put("score", score);
            item.put("earned", correct ? score : 0);
            item.put("answer", q.get("answer"));
            item.put("studentAnswer", correct ? q.get("answer") : wrongAnswer(q));
            item.put("analysis", q.get("analysis"));
            items.add(item);
        }
        // 百分制得分与等级：≥90 优秀、≥80 良好、≥60 合格，其余待提升
        int score = total > 0 ? (int) Math.round(earned * 100.0 / total) : 0;
        String level = score >= 90 ? "优秀" : score >= 80 ? "良好" : score >= 60 ? "合格" : "待提升";

        // 错因统计：按错因类型重新遍历错题计数，并计算占全卷题量的比例（保留 1 位）
        List<Map<String, Object>> errorStats = new ArrayList<>();
        for (String type : errorTypes) {
            long num = items.stream().filter(it -> !Boolean.TRUE.equals(it.get("correct"))
                    && type.equals(errorType(String.valueOf(it.get("knowledge"))))).count();
            errorStats.add(of("name", type, "count", num, "ratio", items.size() > 0 ? Math.round(num * 1000.0 / items.size()) / 10.0 : 0));
        }

        // 知识点正确率：stat[0] / stat[1]，无题目时记 0
        List<Map<String, Object>> knowledgeRows = new ArrayList<>();
        knowledgeStat.forEach((name, stat) -> knowledgeRows.add(of("name", name,
                "rate", stat[1] == 0 ? 0 : (int) Math.round(stat[0] * 100.0 / stat[1]),
                "total", stat[1])));

        // 最薄弱知识点：取正确率最低的一项，兜底为“数控编程”
        String weakest = knowledgeRows.stream()
                .min(Comparator.comparingInt(r -> intValue(r, "rate", 100)))
                .map(r -> String.valueOf(r.get("name"))).orElse("数控编程");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paperId", paperId);
        result.put("score", score);
        result.put("earned", earned);
        result.put("total", total);
        result.put("correctCount", correctCount);
        result.put("accuracy", items.size() == 0 ? 0 : Math.round(correctCount * 1000.0 / items.size()) / 10.0);
        result.put("level", level);
        result.put("timeSpent", "18 分 42 秒");
        result.put("items", items);
        result.put("errorTypes", errorStats);
        result.put("knowledge", knowledgeRows);
        result.put("suggestions", List.of(
                "「" + weakest + "」是本次最薄弱环节，建议安排 15 分钟专项讲评并推送 5 道变式练习。",
                "第 " + firstWrongNo(items) + " 题错误集中在操作顺序，可结合流程图再次演示。",
                "对 3 名连续两次低于 70 分的学生启动一对一辅导，48 小时内跟踪订正。"
        ));
        result.put("classAvg", 74.6);
        // 超过班级平均的比例：以得分 -8 粗略估算，并夹在 8%~96% 之间
        result.put("beatRate", Math.max(8, Math.min(96, score - 8)));
        result.put("gradedAt", now());
        return result;
    }

    /* --------------------------- 个性化学习路径 --------------------------- */

    /**
     * 个性化学习路径总览：KPI、目标岗位、学员进度与岗位轨道。
     *
     * @return 总览数据
     */
    public Map<String, Object> pathOverview() {
        Map<String, Object> data = new LinkedHashMap<>();
        // KPI：完成度与达标率为百分比
        data.put("kpis", List.of(
                kpi("在学路径", "128", "条", "+12 本周", "up"),
                kpi("平均完成度", "68.4", "%", "+4.2% 较上月", "up"),
                kpi("阶段达标率", "82.1", "%", "+1.6% 较上月", "up"),
                kpi("待跟进学员", "17", "人", "3 人高优先", "warn")
        ));
        // 目标岗位：供筛选器使用
        data.put("targets", List.of("数控工艺员", "设备运维工程师", "电气自动化工程师", "幼儿教师"));
        // 学员：progress 为路径完成度（%），risk 为风险等级
        data.put("learners", List.of(
                of("name", "王雨辰", "class", "数控 2302", "target", "数控工艺员", "progress", 42, "stage", "基础补强", "risk", "高", "updated", "今天"),
                of("name", "李昊然", "class", "电气 2302", "target", "设备运维工程师", "progress", 58, "stage", "核心技能", "risk", "高", "updated", "今天"),
                of("name", "陈思远", "class", "机电 2301", "target", "电气自动化工程师", "progress", 66, "stage", "核心技能", "risk", "中", "updated", "昨天"),
                of("name", "周可欣", "class", "机器人 2301", "target", "设备运维工程师", "progress", 74, "stage", "项目实战", "risk", "中", "updated", "昨天"),
                of("name", "赵一鸣", "class", "数控 2302", "target", "数控工艺员", "progress", 81, "stage", "项目实战", "risk", "低", "updated", "2 天前"),
                of("name", "林晓彤", "class", "学前 2301", "target", "幼儿教师", "progress", 88, "stage", "岗位冲刺", "risk", "低", "updated", "3 天前")
        ));
        // 岗位轨道：learners 在学人数，weeks 建议周期，core 核心能力
        data.put("tracks", List.of(
                of("name", "数控工艺员", "learners", 46, "progress", 71, "weeks", 8, "core", "工艺规划 · 刀具选择 · 质量检测"),
                of("name", "设备运维工程师", "learners", 38, "progress", 64, "weeks", 10, "core", "点检保养 · 故障诊断 · 备件管理"),
                of("name", "电气自动化工程师", "learners", 29, "progress", 59, "weeks", 12, "core", "PLC 编程 · 联锁设计 · 产线调试"),
                of("name", "幼儿教师", "learners", 15, "progress", 83, "weeks", 6, "core", "活动设计 · 师幼互动 · 家园沟通")
        ));
        return data;
    }

    /**
     * 生成个性化学习路径：四阶段（基础补强 → 核心技能 → 项目实战 → 岗位冲刺）、
     * 里程碑、能力雷达与风险提示。
     *
     * @param body 请求体（learner / target / className / weeks）
     * @return 学习路径
     */
    public Map<String, Object> generatePath(Map<String, Object> body) {
        String learner = text(body, "learner", "王雨辰");
        String target = text(body, "target", "数控工艺员");
        String className = text(body, "className", "数控 2302");
        // 周期夹在 4~16 周，默认 8 周
        int weeks = Math.max(4, Math.min(16, intValue(body, "weeks", 8)));

        // 阶段时长按周期比例拆分：基础 1/4、技能 1/3、项目 1/4、冲刺固定 1 周
        List<Map<String, Object>> stages = List.of(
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
                        "综合考核 ≥ 85 分并拿到岗位推荐")
        );
        // 里程碑：由各阶段起始周与检查点生成
        List<Map<String, Object>> milestones = new ArrayList<>();
        for (Map<String, Object> s : stages) {
            milestones.add(of("name", s.get("name"), "week", "第 " + s.get("startWeek") + " 周",
                    "goal", s.get("checkpoint")));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("learner", learner);
        result.put("className", className);
        result.put("target", target);
        result.put("weeks", weeks);
        result.put("progress", 42);
        result.put("stages", stages);
        result.put("milestones", milestones);
        result.put("radar", Map.of(
                "indicators", List.of("知识掌握", "实操技能", "问题解决", "安全规范", "协作沟通"),
                "values", List.of(68, 62, 58, 86, 74)
        ));
        result.put("risks", List.of(
                of("title", "数控编程基础薄弱", "level", "高", "detail", "近 3 次测验均低于 70 分，建议前 2 周每天增加 20 分钟专项练习。"),
                of("title", "实操练习时长不足", "level", "中", "detail", "本周车间练习仅 1.5 小时，低于路径要求的 3 小时。")
        ));
        result.put("aiNotes", List.of(
                "路径按「基础 → 技能 → 项目 → 岗位」四阶段递进，每阶段设置可验证的检查点。",
                "若第 2 周测验仍未达标，系统会自动把核心技能阶段延长 1 周并调整资源。",
                "已为" + learner + "推送本周 3 个学习任务，完成后预计掌握度提升 6.2%。"
        ));
        result.put("generatedAt", now());
        return result;
    }

    /* -------------------------------- 数据 -------------------------------- */

    /**
     * 演示题库：20 道题，覆盖数控编程、机械制图、电气控制、液压传动、故障诊断与安全规范，
     * 每题含题型、知识点、难度、分值、题干、选项、答案与解析。
     */
    private static final List<Map<String, Object>> QUESTION_BANK = List.of(
            q("单选", "数控编程", "基础", 5, "G02 指令用于哪种插补？",
                    List.of("A. 直线插补", "B. 顺时针圆弧插补", "C. 逆时针圆弧插补", "D. 暂停"), "B",
                    "G02 为顺时针圆弧插补，G03 为逆时针圆弧插补。"),
            q("单选", "数控编程", "基础", 5, "刀具半径补偿指令是？",
                    List.of("A. G40", "B. G41", "C. G43", "D. G49"), "B",
                    "G41 为左刀补，G42 为右刀补，G40 取消补偿。"),
            q("判断", "数控编程", "基础", 4, "圆弧插补时 I、J 表示圆心相对起点的增量坐标。",
                    List.of("A. 正确", "B. 错误"), "A",
                    "I、J 分别为圆心相对起点在 X、Y 方向的增量。"),
            q("单选", "数控编程", "进阶", 6, "加工铝合金薄壁件时，优先采取的措施是？",
                    List.of("A. 提高进给速度", "B. 减小切削深度并提高转速", "C. 增大刀具半径", "D. 取消冷却"), "B",
                    "薄壁件易变形，应采用小切深、高转速并配合冷却。"),
            q("简答", "数控编程", "挑战", 10, "简述刀具补偿在首件试切中的验证步骤。",
                    List.of(), "对刀→输入补偿值→空运行→单段试切→测量→修正补偿",
                    "需覆盖对刀、补偿输入、空运行、试切测量与修正五个环节。"),
            q("单选", "机械制图", "基础", 5, "三视图中，主视图反映物体的哪些方位关系？",
                    List.of("A. 长与宽", "B. 长与高", "C. 宽与高", "D. 仅长度"), "B",
                    "主视图反映长和高，俯视图反映长和宽，左视图反映宽和高。"),
            q("判断", "机械制图", "基础", 4, "尺寸标注中，Φ 表示半径。",
                    List.of("A. 正确", "B. 错误"), "B",
                    "Φ 表示直径，R 表示半径。"),
            q("单选", "机械制图", "进阶", 6, "剖视图的主要作用是？",
                    List.of("A. 表达外部形状", "B. 表达内部结构", "C. 表达装配关系", "D. 表达尺寸公差"), "B",
                    "剖视图用于清晰表达零件内部不可见结构。"),
            q("单选", "电气控制", "基础", 5, "三相异步电动机正反转控制中，必须设置什么保护？",
                    List.of("A. 互锁", "B. 自锁", "C. 点动", "D. 降压"), "A",
                    "正反转回路必须设置互锁，防止主回路短路。"),
            q("判断", "电气控制", "基础", 4, "热继电器用于电动机的短路保护。",
                    List.of("A. 正确", "B. 错误"), "B",
                    "热继电器用于过载保护，短路保护由熔断器或断路器承担。"),
            q("单选", "电气控制", "进阶", 6, "PLC 梯形图中，串联常开触点实现的是？",
                    List.of("A. 逻辑或", "B. 逻辑与", "C. 逻辑非", "D. 自保持"), "B",
                    "串联常开触点对应逻辑与，并联对应逻辑或。"),
            q("简答", "电气控制", "挑战", 10, "说明电机正反转回路中双重互锁的组成与作用。",
                    List.of(), "接触器常闭触点互锁 + 按钮常闭触点互锁",
                    "双重互锁同时从控制回路与操作层面避免正反转同时吸合。"),
            q("单选", "液压传动", "基础", 5, "液压系统中，溢流阀的主要作用是？",
                    List.of("A. 调节流量", "B. 限定系统最高压力", "C. 过滤油液", "D. 冷却油液"), "B",
                    "溢流阀用于溢流稳压与过载保护，限定系统最高压力。"),
            q("判断", "液压传动", "进阶", 5, "液压缸爬行的常见原因之一是系统内混入空气。",
                    List.of("A. 正确", "B. 错误"), "A",
                    "混入空气会导致压力波动与爬行，需要排气并检查密封。"),
            q("单选", "故障诊断", "基础", 5, "设备出现异常噪音时，第一步应当？",
                    List.of("A. 立即拆解", "B. 断电并确认安全后记录现象", "C. 加大负载观察", "D. 忽略继续运行"), "B",
                    "先断电确认安全，再记录现象并按流程排查。"),
            q("单选", "故障诊断", "进阶", 6, "排查电气故障时，万用表电压档应如何接入？",
                    List.of("A. 串联", "B. 并联", "C. 任意", "D. 断开回路"), "B",
                    "测量电压需并联接入被测两点，测量电流才串联。"),
            q("简答", "故障诊断", "挑战", 10, "简述数控设备报警后的标准化处置流程。",
                    List.of(), "停机断电→记录报警号→查阅手册→排查原因→复位试运行→记录归档",
                    "强调安全确认、报警记录、按手册排查与复产确认。"),
            q("单选", "安全规范", "基础", 5, "进入实训车间必须佩戴的防护用品是？",
                    List.of("A. 安全帽与防护鞋", "B. 手套", "C. 围巾", "D. 耳机"), "A",
                    "车间需佩戴安全帽与防护鞋，旋转设备旁禁止戴手套与围巾。"),
            q("判断", "安全规范", "基础", 4, "设备维修时可以不断电直接操作。",
                    List.of("A. 正确", "B. 错误"), "B",
                    "维修必须断电验电并挂牌上锁，严禁带电操作。"),
            q("多选", "安全规范", "进阶", 6, "设备复产前需要确认的项包括？",
                    List.of("A. 防护装置复位", "B. 试运行观察", "C. 清理现场", "D. 直接满负荷生产"), "ABC",
                    "复产前需确认防护复位、试运行观察并清理现场，禁止直接满负荷。")
    );

    /**
     * 构造一道题。
     *
     * @param type       题型（单选 / 多选 / 判断 / 简答）
     * @param knowledge  知识点
     * @param difficulty 难度（基础 / 进阶 / 挑战）
     * @param score      分值
     * @param stem       题干
     * @param options    选项；简答题为空列表
     * @param answer     标准答案
     * @param analysis   解析
     * @return 题目 Map
     */
    private static Map<String, Object> q(String type, String knowledge, String difficulty, int score,
                                          String stem, List<String> options, String answer, String analysis) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("knowledge", knowledge);
        m.put("difficulty", difficulty);
        m.put("score", score);
        m.put("stem", stem);
        m.put("options", options);
        m.put("answer", answer);
        m.put("analysis", analysis);
        return m;
    }

    /**
     * 难度权重：用于排序，基础 0、进阶 1、挑战 2。
     *
     * @param difficulty 难度标签
     * @return 排序权重
     */
    private static int difficultyWeight(String difficulty) {
        return switch (difficulty) {
            case "基础" -> 0;
            case "进阶" -> 1;
            default -> 2;
        };
    }

    /**
     * 按知识点推断错因类型。
     *
     * @param knowledge 知识点
     * @return 错因类型（概念混淆 / 原理理解偏差 / 步骤遗漏 / 规范不熟）
     */
    private static String errorType(String knowledge) {
        return switch (knowledge) {
            case "数控编程", "机械制图" -> "概念混淆";
            case "电气控制", "液压传动" -> "原理理解偏差";
            case "故障诊断" -> "步骤遗漏";
            default -> "规范不熟";
        };
    }

    /**
     * 生成一个“错误答案”：取第一个与正确答案不同的选项；无选项时返回“（未作答）”。
     *
     * @param q 题目
     * @return 模拟的学生答案
     */
    private static String wrongAnswer(Map<String, Object> q) {
        Object answer = q.get("answer");
        List<?> options = (List<?>) q.get("options");
        // 选项需至少 2 项且答案以选项字母开头（如 "A. ..."），才可能构造错误答案
        if (options != null && options.size() >= 2 && answer instanceof String text) {
            for (Object o : options) {
                String opt = String.valueOf(o);
                if (!opt.startsWith(text)) return opt;
            }
        }
        return "（未作答）";
    }

    /**
     * 找到第一道错题的题号，全对时返回 "1"。
     *
     * @param items 逐题批改结果
     * @return 题号字符串
     */
    private static String firstWrongNo(List<Map<String, Object>> items) {
        for (Map<String, Object> it : items) {
            if (!Boolean.TRUE.equals(it.get("correct"))) return String.valueOf(it.get("no"));
        }
        return "1";
    }

    /**
     * 构造课程条目。
     *
     * @param id       课程 ID
     * @param name     课程名
     * @param classes  授课班级
     * @param chapters 章节数
     * @param focus    教学重点
     * @return 课程 Map
     */
    private static Map<String, Object> course(String id, String name, String classes, int chapters, String focus) {
        return of("id", id, "name", name, "classes", classes, "chapters", chapters, "focus", focus);
    }

    /**
     * 构造教学模板。
     *
     * @param id      模板 ID
     * @param name    模板名
     * @param desc    适用说明
     * @param tag     标签
     * @param minutes 建议课时（分钟）
     * @param tone    颜色语义
     * @return 模板 Map
     */
    private static Map<String, Object> template(String id, String name, String desc, String tag, int minutes, String tone) {
        return of("id", id, "name", name, "desc", desc, "tag", tag, "minutes", minutes, "tone", tone);
    }

    /**
     * 构造课时阶段。
     *
     * @param name       阶段名
     * @param minutes    时长（分钟）
     * @param activities 活动列表
     * @param agent      AI 在该阶段的辅助方式
     * @return 阶段 Map
     */
    private static Map<String, Object> phase(String name, int minutes, List<String> activities, String agent) {
        return of("name", name, "minutes", minutes, "activities", activities, "agent", agent);
    }

    /**
     * 构造分层任务。
     *
     * @param level     层级（基础 / 进阶 / 挑战）
     * @param title     任务标题
     * @param detail    任务说明
     * @param resources 配套资源
     * @return 分层 Map
     */
    private static Map<String, Object> layer(String level, String title, String detail, List<String> resources) {
        return of("level", level, "title", title, "detail", detail, "resources", resources);
    }

    /**
     * 构造配套资源。
     *
     * @param type  资源类型（课件 / 动画 / 题库 / 案例）
     * @param title 资源标题
     * @param meta  资源说明
     * @return 资源 Map
     */
    private static Map<String, Object> resource(String type, String title, String meta) {
        return of("type", type, "title", title, "meta", meta);
    }

    /**
     * 构造学习路径阶段。
     *
     * @param index      阶段序号（从 1 开始）
     * @param name       阶段名
     * @param span       阶段周数
     * @param progress   该阶段初始完成度（%）
     * @param goal       阶段目标
     * @param resources  学习资源
     * @param checkpoint 检查点标准
     * @return 阶段 Map；startWeek 由序号推算（第 1 阶段从第 1 周开始，之后为 2n-1）
     */
    private static Map<String, Object> stage(int index, String name, int span, int progress,
                                             String goal, List<String> resources, String checkpoint) {
        int startWeek = index == 1 ? 1 : index * 2 - 1;
        return of("index", index, "name", name, "weeks", span, "startWeek", startWeek,
                "progress", progress, "goal", goal, "resources", resources, "checkpoint", checkpoint);
    }

    /**
     * 构造 KPI 卡片。
     *
     * @param label 指标名
     * @param value 展示值
     * @param unit  单位
     * @param delta 环比说明
     * @param tone  颜色语义
     * @return KPI Map
     */
    private static Map<String, Object> kpi(String label, String value, String unit, String delta, String tone) {
        return of("label", label, "value", value, "unit", unit, "delta", delta, "tone", tone);
    }

    /**
     * 按“键、值、键、值……”序列构造有序 Map。
     *
     * @param pairs 交替传入的键与值
     * @return 保持插入顺序的 Map；末尾多余的键会被忽略
     */
    private static Map<String, Object> of(Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        // 步长 2：pairs[0] 为键、pairs[1] 为值
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            m.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return m;
    }

    /**
     * 读取字符串参数，缺失或空白时返回默认值。
     *
     * @param body     请求体，可为 null
     * @param key      字段名
     * @param fallback 默认值
     * @return 参数值
     */
    private static String text(Map<String, Object> body, String key, String fallback) {
        if (body == null) return fallback;
        Object v = body.get(key);
        return v == null || String.valueOf(v).isBlank() ? fallback : String.valueOf(v);
    }

    /**
     * 读取整型参数：支持 Number 与可解析字符串，失败时返回默认值。
     *
     * @param body     请求体，可为 null
     * @param key      字段名
     * @param fallback 默认值
     * @return 整型参数值
     */
    private static int intValue(Map<String, Object> body, String key, int fallback) {
        if (body == null) return fallback;
        Object v = body.get(key);
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return fallback;
        }
    }

    /**
     * 读取字符串列表参数；非列表或缺失时返回空列表。
     *
     * @param body 请求体，可为 null
     * @param key  字段名
     * @return 字符串列表
     */
    private static List<String> strings(Map<String, Object> body, String key) {
        if (body == null) return List.of();
        Object v = body.get(key);
        if (v instanceof List<?> list) {
            List<String> result = new ArrayList<>();
            for (Object o : list) result.add(String.valueOf(o));
            return result;
        }
        return List.of();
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
     * 按模板 ID 返回模板名称。
     *
     * @param id 模板 ID
     * @return 模板名
     */
    private static String templateName(String id) {
        return switch (id) {
            case "project" -> "项目式教学";
            case "task" -> "任务驱动";
            case "review" -> "复习提升";
            default -> "理实一体化";
        };
    }

    /**
     * 当前时间字符串，格式 yyyy-MM-dd HH:mm:ss。
     *
     * @return 当前时间
     */
    private static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
