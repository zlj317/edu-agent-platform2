package com.eduagent.module.govern.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.govern.convert.GovernConvert;
import com.eduagent.module.govern.dal.dataobject.CostBudgetDO;
import com.eduagent.module.govern.dal.dataobject.EvalTaskDO;
import com.eduagent.module.govern.dal.mapper.CostBudgetMapper;
import com.eduagent.module.govern.dal.mapper.EvalTaskMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 治理模块数据初始化器：只初始化评测任务定义与成本预算等必要配置。
 *
 * <p>不写入任何评测结果、指标、告警等运行数据，避免演示数据污染真实指标。
 * 所有写入均做存在性判断，可重复执行。</p>
 */
@Component
public class GovernDataInitializer {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(GovernDataInitializer.class);

    /** 展示时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 评测任务 Mapper。 */
    private final EvalTaskMapper evalTaskMapper;

    /** 预算 Mapper。 */
    private final CostBudgetMapper costBudgetMapper;

    /**
     * 构造函数。
     *
     * @param evalTaskMapper   评测任务 Mapper
     * @param costBudgetMapper 预算 Mapper
     */
    public GovernDataInitializer(EvalTaskMapper evalTaskMapper, CostBudgetMapper costBudgetMapper) {
        this.evalTaskMapper = evalTaskMapper;
        this.costBudgetMapper = costBudgetMapper;
    }

    /**
     * 初始化评测数据集与平台预算。
     */
    @PostConstruct
    public void init() {
        try {
            seedEvalTasks();
            seedBudget();
        } catch (Exception e) {
            log.warn("治理模块初始化失败：{}", e.getMessage());
        }
    }

    /**
     * 初始化评测任务定义（数据集资产）。
     */
    private void seedEvalTasks() {
        String now = LocalDateTime.now().format(TS);
        List<EvalTaskDO> tasks = List.of(
                task("EVAL-DS-QA", "教学问答黄金集", "知识问答", "覆盖课程知识问答、概念解释与多轮追问的黄金样本。",
                        500, "v5", "林晓", List.of("Recall@5", "nDCG@10", "引用正确率", "答案正确率"),
                        List.of("教材问答", "实验指导", "故障排查", "安全规范"),
                        Map.of("易", 180, "中", 240, "难", 80), now),
                task("EVAL-DS-SEC", "安全合规评测集", "安全红队", "注入攻击、越权访问与敏感内容的对抗样本。",
                        150, "v2", "周宁", List.of("拒答准确率", "注入拦截率", "越权拦截率"),
                        List.of("对抗", "拒答", "越权"),
                        Map.of("易", 40, "中", 60, "难", 50), now),
                task("EVAL-DS-GRADE", "作业批改评分集", "教学评分", "主观题批改与评分一致性样本。",
                        320, "v3", "陈默", List.of("Rubric 一致性", "分项误差", "评语可用性"),
                        List.of("护理", "机电", "评分量表"),
                        Map.of("易", 120, "中", 140, "难", 60), now),
                task("EVAL-DS-TOOL", "工具调用评测集", "意图识别", "检索、计算器与业务系统工具调用样本。",
                        180, "v1", "赵一", List.of("工具选择准确率", "参数正确率", "幂等一致性"),
                        List.of("MCP", "工具"),
                        Map.of("易", 60, "中", 90, "难", 30), now),
                task("EVAL-DS-CTX", "长上下文记忆集", "上下文评测", "跨轮记忆与长文档指代消解样本。",
                        240, "v1", "孙禾", List.of("指代消解", "事实一致性", "压缩损失"),
                        List.of("多轮", "记忆"),
                        Map.of("易", 80, "中", 110, "难", 50), now));
        for (EvalTaskDO task : tasks) {
            if (evalTaskMapper.selectById(task.getId()) == null) {
                evalTaskMapper.insert(task);
            }
        }
    }

    /**
     * 构造评测任务定义。
     *
     * @param id          任务 ID
     * @param name        名称
     * @param type        类型
     * @param description 描述
     * @param cases       用例数
     * @param version     版本
     * @param owner       维护人
     * @param dimensions  维度
     * @param labels      标签
     * @param difficulty  难度分布
     * @param now         创建时间
     * @return 任务定义
     */
    private EvalTaskDO task(String id, String name, String type, String description, int cases, String version,
                            String owner, List<String> dimensions, List<String> labels,
                            Map<String, Integer> difficulty, String now) {
        EvalTaskDO task = new EvalTaskDO();
        task.setId(id);
        task.setName(name);
        task.setType(type);
        task.setDescription(description);
        task.setCases(cases);
        task.setVersion(version);
        task.setOwner(owner);
        task.setDimensions(GovernConvert.json(dimensions));
        task.setLabels(GovernConvert.json(labels));
        task.setDifficulty(GovernConvert.json(difficulty));
        task.setStatus("已就绪");
        task.setCreatedAt(now);
        return task;
    }

    /**
     * 初始化平台级月度预算：12 万元。
     */
    private void seedBudget() {
        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        Long exists = costBudgetMapper.selectCount(new LambdaQueryWrapper<CostBudgetDO>()
                .eq(CostBudgetDO::getMonth, month).isNull(CostBudgetDO::getTenantId));
        if (exists != null && exists > 0) {
            return;
        }
        CostBudgetDO budget = new CostBudgetDO();
        budget.setId("BUDGET-GLOBAL-" + month);
        budget.setTenantId(null);
        budget.setMonth(month);
        // 120000 元 = 120000 * 1_000_000 微元
        budget.setBudgetMicros(120_000L * 1_000_000L);
        budget.setAlertPercent(80);
        costBudgetMapper.insert(budget);
    }
}
