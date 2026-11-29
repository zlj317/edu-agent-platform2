package com.eduagent.kernel.teaching;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教学域演示数据服务：学情诊断、AI 实训陪练。
 * 数据用于展示教育场景下的 Agent 能力，真实环境可替换为教学数据中台。
 * <p>
 * 在平台中的位置：教学业务展示层的数据装配器，被教学控制台直接调用；不依赖外部端口，
 * 全部为内存中的结构化演示数据。关键规则：掌握度为百分制，趋势为环比百分点；
 * 实训评测分数由“轮次 + 场景哈希”计算并截断在 98 分以内。
 */
@Service
public class TeachingService {

    /**
     * 学情诊断总览：KPI、班级掌握度、知识点热力图、薄弱点、趋势、预警学员、教学洞察与知识图谱。
     *
     * @return 学情总览数据
     */
    public Map<String, Object> learningOverview() {
        Map<String, Object> data = new LinkedHashMap<>();

        // KPI 卡片：value 为展示值，delta 为环比，tone 决定颜色语义
        data.put("kpis", List.of(
                kpi("覆盖班级", "18", "个", "+2 本月", "up"),
                kpi("平均掌握度", "82.4", "%", "+3.8% 较上月", "up"),
                kpi("薄弱知识点", "6", "个", "-2 较上周", "down"),
                kpi("预警学员", "23", "人", "+5 本周", "warn")
        ));

        // 班级列表：students 为人数，mastery 为平均掌握度，trend 为环比，risk 为预警人数
        data.put("classes", List.of(
                learningClass("数控 2301", "2023 级", 42, 86.2, 2.4, 2),
                learningClass("数控 2302", "2023 级", 40, 81.5, 1.2, 3),
                learningClass("机电 2301", "2023 级", 45, 78.9, -0.8, 5),
                learningClass("机器人 2301", "2023 级", 38, 84.6, 3.1, 2),
                learningClass("电气 2302", "2023 级", 41, 76.4, -1.5, 6),
                learningClass("学前 2301", "2023 级", 36, 88.1, 2.8, 1)
        ));

        // 热力图：cols 为知识点，rows 为班级 × 各知识点掌握度（百分制）
        data.put("heatmap", Map.of(
                "cols", List.of("机械制图", "数控编程", "电气控制", "液压传动", "故障诊断", "安全规范"),
                "rows", List.of(
                        heatRow("数控 2301", new int[]{92, 88, 84, 86, 83, 95}),
                        heatRow("数控 2302", new int[]{88, 82, 79, 81, 76, 91}),
                        heatRow("机电 2301", new int[]{84, 72, 82, 78, 71, 89}),
                        heatRow("机器人 2301", new int[]{86, 81, 88, 74, 80, 93}),
                        heatRow("电气 2302", new int[]{79, 68, 85, 70, 66, 87}),
                        heatRow("学前 2301", new int[]{90, 86, 91, 88, 89, 96})
                )
        ));

        // 知识点维度：mastery 为掌握度，delta 为较上次的百分点变化
        data.put("knowledge", List.of(
                knowledge("数控编程", 74, -3.2),
                knowledge("故障诊断", 71, -1.8),
                knowledge("液压传动", 78, 1.2),
                knowledge("电气控制", 83, 2.6),
                knowledge("机械制图", 86, 1.9),
                knowledge("安全规范", 91, 0.8)
        ));

        // 趋势：mastery 为实际曲线，target 为 85 分目标线
        data.put("trend", Map.of(
                "dates", List.of("10-06", "10-13", "10-20", "10-27", "11-03", "11-10", "11-17", "11-24"),
                "mastery", List.of(73.2, 74.8, 76.1, 77.4, 78.9, 80.2, 81.5, 82.4),
                "target", List.of(85, 85, 85, 85, 85, 85, 85, 85)
        ));

        // 预警学员：mastery 越低、risk 越高；lastActive 为最近活跃时间
        data.put("atRisk", List.of(
                risk("王雨辰", "数控 2302", 61, "高", "连续 2 次实训未达标，数控编程得分偏低", "2 天前"),
                risk("李昊然", "电气 2302", 64, "高", "故障诊断耗时超均值 2.3 倍，存在安全规范漏项", "今天"),
                risk("陈思远", "机电 2301", 69, "中", "液压传动单元练习完成率 52%", "3 天前"),
                risk("周可欣", "机器人 2301", 72, "中", "示教编程坐标换算错误频发", "1 天前"),
                risk("赵一鸣", "数控 2302", 74, "中", "近两周提问与练习时长下降 40%", "4 天前")
        ));

        // 教学洞察：每条含现象、数据依据与建议动作
        data.put("insights", List.of(
                Map.of("title", "数控编程集中失分", "detail", "3 个班级在「G02/G03 圆弧插补」题目上平均得分 68，低于年级均值 14 分。",
                        "action", "为数控 2302 生成 15 分钟微课 + 5 道针对性练习"),
                Map.of("title", "排故流程不完整", "detail", "故障诊断实训中 42% 的学员遗漏「断电验电」步骤，安全规范存在系统性缺口。",
                        "action", "推送安全操作清单，并在实训开场加入强制确认"),
                Map.of("title", "学前专业表现突出", "detail", "学前 2301 家园沟通陪练平均分 92，可沉淀为优秀话术模板。",
                        "action", "将高分对话提炼为 Prompt 模板，供其他班级复用")
        ));

        // 知识图谱：node.type 区分 course / unit / skill，edge.label 表示包含 / 前置 / 关联 / 约束
        data.put("graph", Map.of(
                "nodes", List.of(
                        gnode("n0", "数控加工工艺", "course", 50, 48),
                        gnode("n1", "数控编程", "unit", 24, 27),
                        gnode("n2", "刀具与夹具", "unit", 24, 71),
                        gnode("n3", "故障诊断", "unit", 77, 26),
                        gnode("n4", "安全规范", "unit", 78, 72),
                        gnode("n5", "G 代码", "skill", 8, 12),
                        gnode("n6", "宏程序", "skill", 9, 42),
                        gnode("n7", "对刀操作", "skill", 38, 8),
                        gnode("n8", "报警排查", "skill", 92, 12),
                        gnode("n9", "急停处置", "skill", 92, 48),
                        gnode("n10", "主轴维护", "skill", 92, 85),
                        gnode("n11", "夹具校准", "skill", 55, 90)
                ),
                "edges", List.of(
                        gedge("n0", "n1", "包含"), gedge("n0", "n2", "包含"),
                        gedge("n0", "n3", "包含"), gedge("n0", "n4", "包含"),
                        gedge("n1", "n5", "前置"), gedge("n1", "n6", "前置"),
                        gedge("n2", "n7", "前置"), gedge("n2", "n11", "前置"),
                        gedge("n3", "n8", "前置"), gedge("n3", "n9", "关联"),
                        gedge("n4", "n9", "约束"), gedge("n4", "n10", "关联"),
                        gedge("n5", "n7", "关联"), gedge("n8", "n10", "关联")
                )
        ));

        return data;
    }

    /**
     * 生成班级专项提升方案：定位薄弱环节 → 分层练习 → 课堂微课与实训 → 复测跟踪。
     *
     * @param body 请求体（target 班级、focus 知识点），可为 null
     * @return 干预方案，含步骤、预期效果与生成时间
     */
    public Map<String, Object> intervention(Map<String, Object> body) {
        // target / focus 缺省为“数控 2302 / 数控编程”
        String target = body == null ? null : String.valueOf(body.getOrDefault("target", "数控 2302"));
        String focus = body == null ? null : String.valueOf(body.getOrDefault("focus", "数控编程"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", target + " · " + focus + " 专项提升方案");
        result.put("summary", "基于近 4 周练习、实训与提问数据生成，预计 3 周内将班级掌握度提升 6-8 个百分点，预警人数下降 40%。");
        result.put("steps", List.of(
                planStep(1, "定位薄弱环节", "分析「G02/G03 圆弧插补」「刀具半径补偿」两类题目的错题分布，定位到 11 名重点学员。", "AI 学情分析", "今天"),
                planStep(2, "生成分层练习", "为高/中/低三档学员分别生成 8 / 12 / 15 题的分层练习，难度按掌握度动态调整。", "Agent 内容生成", "1 天"),
                planStep(3, "课堂微课 + 实训", "安排 15 分钟微课讲解圆弧插补，随后在数控仿真台完成 2 个工件的对刀与加工。", "任课教师", "3 天"),
                planStep(4, "复测与跟踪", "一周后复测同知识点，对比掌握度与错题率，未达标学员进入一对一辅导队列。", "教研组", "7 天")
        ));
        result.put("expected", Map.of("mastery", "+7.6%", "risk", "-9 人", "hours", "6.5 课时"));
        result.put("generatedAt", java.time.LocalDateTime.now().toString());
        return result;
    }

    /**
     * 实训陪练场景库：4 个场景（数控排故、机器人示教、电气排故、家园沟通），
     * 每个场景含背景、开场白、分步对话与评分维度，并附历史记录与统计。
     *
     * @return 场景列表、历史与统计
     */
    public Map<String, Object> trainingScenarios() {
        // 场景：difficulty 为入门 / 进阶，minutes 为预计时长，rubric 为评分维度（各 25 分权重）
        List<Map<String, Object>> scenarios = List.of(
                scenario("SC-01", "数控机床 AL.32 报警排故", "设备工程师", "数控车间",
                        "一台立式加工中心在自动运行中触发 AL.32 报警，产线停滞。你需要与现场操作员配合完成排故并恢复生产。",
                        "进阶", 12, List.of("故障诊断", "安全规范", "沟通协作"),
                        "操作员：师傅，机床突然停了，面板显示 AL.32，工件还在主轴里，现在怎么办？",
                        List.of(
                                step("先确认安全状态", "操作员：已按下急停，主轴完全停止，防护门已打开。", "你首先应该做什么？"),
                                step("读取报警与参数", "操作员：报警号 AL.32，伺服负载率 92%，X 轴有异响。", "接下来如何定位？"),
                                step("给出处置方案", "操作员：按你的方案处理，机床恢复待机。", "请说明处置步骤与复产确认项。")
                        ),
                        rubric("安全规范", "故障诊断", "步骤完整性", "沟通表达")),
                scenario("SC-02", "工业机器人示教编程", "机器人调试员", "智能制造实训室",
                        "六轴机器人需要完成码垛轨迹示教，节拍要求 28 秒以内，且不能与围栏发生干涉。",
                        "入门", 15, List.of("示教编程", "坐标变换", "节拍优化"),
                        "工程师：新工位要上线码垛，你先示教一条安全、节拍达标的轨迹。",
                        List.of(
                                step("确认坐标系", "工程师：工具坐标系已标定，基坐标系需要你确认。", "如何确认坐标系？"),
                                step("示教关键点", "工程师：抓取点、抬升点、放置点已记录。", "如何保证轨迹不干涉？"),
                                step("优化节拍", "工程师：当前节拍 31 秒，还差 3 秒。", "给出提速方案。")
                        ),
                        rubric("坐标变换", "轨迹规划", "节拍优化", "安全确认")),
                scenario("SC-03", "电气控制柜故障排查", "电气维修工", "电气实训中心",
                        "控制柜上电后接触器反复吸合，PLC 输入指示灯闪烁。请在保证安全的前提下完成排查。",
                        "进阶", 10, List.of("电气识图", "万用表测量", "安全操作"),
                        "班组长：柜子一直哒哒响，你先看看是什么问题，注意安全。",
                        List.of(
                                step("断电验电", "班组长：总电源已断开并挂牌。", "开始排查前还需要做什么？"),
                                step("检查控制回路", "班组长：控制变压器输出电压 24V 正常。", "下一步测量哪里？"),
                                step("定位并修复", "班组长：找到松动端子，已重新压接。", "如何验证修复有效？")
                        ),
                        rubric("安全操作", "电气识图", "测量规范", "排故效率")),
                scenario("SC-04", "家园沟通 · 幼儿冲突处理", "幼儿园教师", "家园沟通实训室",
                        "两名幼儿在区域活动中发生推搡，家长情绪激动来到园所。请用专业、共情的方式完成沟通。",
                        "入门", 8, List.of("共情沟通", "事实陈述", "方案共建"),
                        "家长：我家孩子脸上有抓痕，你们老师是怎么看孩子的？今天必须给我一个说法。",
                        List.of(
                                step("共情与安抚", "家长：我也不是不讲理，就是心疼孩子。", "如何回应家长情绪？"),
                                step("陈述事实", "家长：那到底是谁先动的手？", "如何客观说明经过？"),
                                step("共建方案", "家长：那以后怎么避免？", "给出可执行的改进措施。")
                        ),
                        rubric("共情沟通", "事实陈述", "方案共建", "专业表达"))
        );

        return Map.of(
                "scenarios", scenarios,
                "history", List.of(
                        history("11-27", "数控机床 AL.32 报警排故", 88, true),
                        history("11-25", "工业机器人示教编程", 84, true),
                        history("11-22", "电气控制柜故障排查", 71, false),
                        history("11-20", "家园沟通 · 幼儿冲突处理", 93, true),
                        history("11-18", "数控机床 AL.32 报警排故", 79, true)
                ),
                "stats", Map.of("total", 126, "passRate", "86.5%", "avgScore", 84.2, "bestScenario", "家园沟通")
        );
    }

    /**
     * 实训评测：根据对话轮次与场景计算得分，输出等级、分维度得分、优劣项与雷达数据。
     *
     * @param body 请求体（rounds 对话轮次列表、scenarioId 场景 ID），可为 null
     * @return 评测结果
     */
    public Map<String, Object> trainingEvaluate(Map<String, Object> body) {
        // 轮次越多得分越高（每轮 +4 分），最多计入 5 轮
        int rounds = body != null && body.get("rounds") instanceof List<?> l ? l.size() : 0;
        String scenarioId = body == null ? "SC-01" : String.valueOf(body.getOrDefault("scenarioId", "SC-01"));
        // 用场景 ID 哈希取 0~6 的偏置，保证同场景得分稳定
        int seed = Math.abs(scenarioId.hashCode()) % 7;
        // 基础 72 分 + 轮次加成 + 场景偏置，上限 98 分
        int score = Math.min(98, 72 + Math.min(rounds, 5) * 4 + seed);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("score", score);
        // 等级阈值：≥90 优秀、≥80 良好、≥70 合格，其余待提升
        result.put("level", score >= 90 ? "优秀" : score >= 80 ? "良好" : score >= 70 ? "合格" : "待提升");
        // 分维度得分：在总分基础上做 ±4 的偏移，并限制在 60~100 之间
        result.put("dimensions", List.of(
                dimension("安全规范", Math.min(100, score + 4)),
                dimension("步骤完整性", Math.max(60, score - 3)),
                dimension("诊断准确性", Math.min(100, score + 1)),
                dimension("沟通表达", Math.max(62, score - 1))
        ));
        result.put("strengths", List.of(
                "处置顺序清晰，先断电验电再动手排查",
                "能主动向现场人员确认设备状态与报警信息"
        ));
        result.put("improvements", List.of(
                "报警复位后未说明试运行与观察项，建议补充复产确认清单",
                "对伺服负载异常的判断可结合历史趋势，避免只做单点排查"
        ));
        result.put("suggestion", "建议再完成 2 次同类场景陪练，并复习《数控设备报警处置手册》第 3 章；重点练习复产前的安全确认口述。");
        // 雷达图：5 个维度，效率维度取总分 -5 且不低于 58
        result.put("radar", Map.of(
                "indicators", List.of("安全规范", "步骤完整性", "诊断准确性", "沟通表达", "效率"),
                "values", List.of(Math.min(100, score + 4), Math.max(60, score - 3), Math.min(100, score + 1), Math.max(62, score - 1), Math.max(58, score - 5))
        ));
        return result;
    }

    /**
     * 构造 KPI 卡片。
     *
     * @param label 指标名
     * @param value 展示值
     * @param unit  单位
     * @param delta 环比描述
     * @param tone  颜色语义（up / down / warn）
     * @return KPI Map
     */
    private Map<String, Object> kpi(String label, String value, String unit, String delta, String tone) {
        return Map.of("label", label, "value", value, "unit", unit, "delta", delta, "tone", tone);
    }

    /**
     * 构造班级掌握度条目。
     *
     * @param name    班级名
     * @param grade   年级
     * @param students 人数
     * @param mastery  平均掌握度（百分制）
     * @param trend    环比变化（百分点）
     * @param risk     预警人数
     * @return 班级 Map
     */
    private Map<String, Object> learningClass(String name, String grade, int students, double mastery, double trend, int risk) {
        return Map.of("name", name, "grade", grade, "students", students, "mastery", mastery, "trend", trend, "risk", risk);
    }

    /**
     * 构造热力图的一行：把 int 数组转为 List，便于前端序列化。
     *
     * @param name   班级名
     * @param values 各知识点掌握度
     * @return 热力行 Map
     */
    private Map<String, Object> heatRow(String name, int[] values) {
        List<Integer> list = new ArrayList<>();
        // 逐项装箱，前端图表库需要 List 结构
        for (int v : values) {
            list.add(v);
        }
        return Map.of("class", name, "values", list);
    }

    /**
     * 构造知识点掌握度条目。
     *
     * @param name    知识点名
     * @param mastery 掌握度（百分制）
     * @param delta   环比变化（百分点）
     * @return 知识点 Map
     */
    private Map<String, Object> knowledge(String name, int mastery, double delta) {
        return Map.of("name", name, "mastery", mastery, "delta", delta);
    }

    /**
     * 构造预警学员条目。
     *
     * @param name       学生姓名
     * @param clazz      班级
     * @param mastery    掌握度
     * @param level      风险等级（高 / 中 / 低）
     * @param reason     预警原因
     * @param lastActive 最近活跃时间
     * @return 预警 Map
     */
    private Map<String, Object> risk(String name, String clazz, int mastery, String level, String reason, String lastActive) {
        return Map.of("name", name, "class", clazz, "mastery", mastery, "risk", level, "reason", reason, "lastActive", lastActive);
    }

    /**
     * 构造干预方案的一步。
     *
     * @param step   步骤序号
     * @param title  步骤标题
     * @param detail 具体做法
     * @param owner  责任方
     * @param eta    预计完成时间
     * @return 步骤 Map
     */
    private Map<String, Object> planStep(int step, String title, String detail, String owner, String eta) {
        return Map.of("step", step, "title", title, "detail", detail, "owner", owner, "eta", eta);
    }

    /**
     * 构造知识图谱节点（坐标用于前端布局）。
     *
     * @param id   节点 ID
     * @param name 节点名
     * @param type 节点类型（course / unit / skill）
     * @param x    横向坐标（0~100）
     * @param y    纵向坐标（0~100）
     * @return 节点 Map
     */
    private Map<String, Object> gnode(String id, String name, String type, double x, double y) {
        return Map.of("id", id, "name", name, "type", type, "x", x, "y", y);
    }

    /**
     * 构造知识图谱边。
     *
     * @param source 起点节点 ID
     * @param target 终点节点 ID
     * @param label  关系标签（包含 / 前置 / 关联 / 约束）
     * @return 边 Map
     */
    private Map<String, Object> gedge(String source, String target, String label) {
        return Map.of("source", source, "target", target, "label", label);
    }

    /**
     * 构造一个实训场景。
     *
     * @param id         场景 ID
     * @param title      场景标题
     * @param role       学员扮演的角色
     * @param scene      实训地点
     * @param background 背景描述
     * @param level      难度（入门 / 进阶）
     * @param minutes    预计时长（分钟）
     * @param skills     考察技能
     * @param opening    对方开场白
     * @param steps      分步对话（含对方回复与追问）
     * @param rubric     评分维度
     * @return 场景 Map
     */
    private Map<String, Object> scenario(String id, String title, String role, String scene, String background,
                                         String level, int minutes, List<String> skills, String opening,
                                         List<Map<String, Object>> steps, Map<String, Object> rubric) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("role", role);
        m.put("scene", scene);
        m.put("background", background);
        m.put("difficulty", level);
        m.put("minutes", minutes);
        m.put("skills", skills);
        m.put("opening", opening);
        m.put("steps", steps);
        m.put("rubric", rubric);
        return m;
    }

    /**
     * 构造一步对话。
     *
     * @param title  步骤标题
     * @param reply  对方（操作员 / 家长等）的回复
     * @param prompt 向学员提出的问题
     * @return 步骤 Map
     */
    private Map<String, Object> step(String title, String reply, String prompt) {
        return Map.of("title", title, "reply", reply, "prompt", prompt);
    }

    /**
     * 构造评分量表：每个维度均分权重（演示按维度数量平均分配 100 分）。
     *
     * @param labels 评分维度名称
     * @return 量表 Map
     */
    private Map<String, Object> rubric(String... labels) {
        List<Map<String, Object>> list = new ArrayList<>();
        // 权重固定 25（4 个维度时合计 100），维度数量不同时前端按比例归一化
        for (String label : labels) {
            list.add(Map.of("label", label, "weight", 25));
        }
        return Map.of("dimensions", list);
    }

    /**
     * 构造一条实训历史记录。
     *
     * @param date     日期
     * @param scenario 场景标题
     * @param score    得分
     * @param pass     是否通过
     * @return 历史记录 Map
     */
    private Map<String, Object> history(String date, String scenario, int score, boolean pass) {
        return Map.of("date", date, "scenario", scenario, "score", score, "pass", pass);
    }

    /**
     * 构造评测维度得分。
     *
     * @param label 维度名
     * @param score 得分
     * @return 维度 Map
     */
    private Map<String, Object> dimension(String label, int score) {
        return Map.of("label", label, "score", score);
    }
}
