package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 评测运行结果数据对象，对应表 {@code eval_run}。
 *
 * <p>每次发起评测都会基于真实运行时指标（延迟、错误率、成本）计算得分并写入本表；
 * metrics / baseline / delta / gate_rules / cases 以 JSON 字符串保存，读取时还原为
 * 与旧版接口一致的嵌套结构。</p>
 */
@TableName("eval_run")
public class EvalRunDO extends BaseDO {

    /** 运行 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 任务（数据集）ID。 */
    private String taskId;

    /** 运行名称。 */
    private String name;

    /** 数据集 ID。 */
    private String datasetId;

    /** 数据集名称（冗余展示）。 */
    private String datasetName;

    /** 评测类型。 */
    private String type;

    /** 运行状态：已完成 / 未通过。 */
    private String status;

    /** 模型 ID。 */
    private String model;

    /** Prompt 版本。 */
    private String promptVersion;

    /** Agent 名称。 */
    private String agent;

    /** 开始时间（yyyy-MM-dd HH:mm）。 */
    private String startedAt;

    /** 实际计算耗时（秒）。 */
    private Integer durationSec;

    /** 当前指标，JSON 对象。 */
    private String metrics;

    /** 基线指标，JSON 对象。 */
    private String baseline;

    /** 指标差值，JSON 对象。 */
    private String delta;

    /** 门禁结论：PASS / FAIL。 */
    private String gate;

    /** 评测成本（元）。 */
    private Double cost;

    /** 结论说明。 */
    private String conclusion;

    /** 负责人。 */
    private String owner;

    /** 用例数量。 */
    private Integer caseCount;

    /** 进度百分比。 */
    private Integer progress;

    /** 门禁规则，JSON 数组。 */
    private String gateRules;

    /** 样例用例，JSON 数组。 */
    private String cases;

    /** 所属租户。 */
    private String tenantId;

    /** 展示用创建时间。 */
    private String createdAt;

    /** 获取运行 ID。 @return 运行 ID */
    public String getId() { return id; }

    /** 设置运行 ID。 @param id 运行 ID */
    public void setId(String id) { this.id = id; }

    /** 获取任务 ID。 @return 任务 ID */
    public String getTaskId() { return taskId; }

    /** 设置任务 ID。 @param taskId 任务 ID */
    public void setTaskId(String taskId) { this.taskId = taskId; }

    /** 获取运行名称。 @return 运行名称 */
    public String getName() { return name; }

    /** 设置运行名称。 @param name 运行名称 */
    public void setName(String name) { this.name = name; }

    /** 获取数据集 ID。 @return 数据集 ID */
    public String getDatasetId() { return datasetId; }

    /** 设置数据集 ID。 @param datasetId 数据集 ID */
    public void setDatasetId(String datasetId) { this.datasetId = datasetId; }

    /** 获取数据集名称。 @return 数据集名称 */
    public String getDatasetName() { return datasetName; }

    /** 设置数据集名称。 @param datasetName 数据集名称 */
    public void setDatasetName(String datasetName) { this.datasetName = datasetName; }

    /** 获取评测类型。 @return 评测类型 */
    public String getType() { return type; }

    /** 设置评测类型。 @param type 评测类型 */
    public void setType(String type) { this.type = type; }

    /** 获取运行状态。 @return 运行状态 */
    public String getStatus() { return status; }

    /** 设置运行状态。 @param status 运行状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取模型 ID。 @return 模型 ID */
    public String getModel() { return model; }

    /** 设置模型 ID。 @param model 模型 ID */
    public void setModel(String model) { this.model = model; }

    /** 获取 Prompt 版本。 @return Prompt 版本 */
    public String getPromptVersion() { return promptVersion; }

    /** 设置 Prompt 版本。 @param promptVersion Prompt 版本 */
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }

    /** 获取 Agent 名称。 @return Agent 名称 */
    public String getAgent() { return agent; }

    /** 设置 Agent 名称。 @param agent Agent 名称 */
    public void setAgent(String agent) { this.agent = agent; }

    /** 获取开始时间。 @return 开始时间 */
    public String getStartedAt() { return startedAt; }

    /** 设置开始时间。 @param startedAt 开始时间 */
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }

    /** 获取耗时（秒）。 @return 耗时（秒） */
    public Integer getDurationSec() { return durationSec; }

    /** 设置耗时（秒）。 @param durationSec 耗时（秒） */
    public void setDurationSec(Integer durationSec) { this.durationSec = durationSec; }

    /** 获取当前指标 JSON。 @return 当前指标 JSON */
    public String getMetrics() { return metrics; }

    /** 设置当前指标 JSON。 @param metrics 当前指标 JSON */
    public void setMetrics(String metrics) { this.metrics = metrics; }

    /** 获取基线指标 JSON。 @return 基线指标 JSON */
    public String getBaseline() { return baseline; }

    /** 设置基线指标 JSON。 @param baseline 基线指标 JSON */
    public void setBaseline(String baseline) { this.baseline = baseline; }

    /** 获取差值 JSON。 @return 差值 JSON */
    public String getDelta() { return delta; }

    /** 设置差值 JSON。 @param delta 差值 JSON */
    public void setDelta(String delta) { this.delta = delta; }

    /** 获取门禁结论。 @return 门禁结论 */
    public String getGate() { return gate; }

    /** 设置门禁结论。 @param gate 门禁结论 */
    public void setGate(String gate) { this.gate = gate; }

    /** 获取成本（元）。 @return 成本（元） */
    public Double getCost() { return cost; }

    /** 设置成本（元）。 @param cost 成本（元） */
    public void setCost(Double cost) { this.cost = cost; }

    /** 获取结论说明。 @return 结论说明 */
    public String getConclusion() { return conclusion; }

    /** 设置结论说明。 @param conclusion 结论说明 */
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }

    /** 获取负责人。 @return 负责人 */
    public String getOwner() { return owner; }

    /** 设置负责人。 @param owner 负责人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取用例数量。 @return 用例数量 */
    public Integer getCaseCount() { return caseCount; }

    /** 设置用例数量。 @param caseCount 用例数量 */
    public void setCaseCount(Integer caseCount) { this.caseCount = caseCount; }

    /** 获取进度。 @return 进度 */
    public Integer getProgress() { return progress; }

    /** 设置进度。 @param progress 进度 */
    public void setProgress(Integer progress) { this.progress = progress; }

    /** 获取门禁规则 JSON。 @return 门禁规则 JSON */
    public String getGateRules() { return gateRules; }

    /** 设置门禁规则 JSON。 @param gateRules 门禁规则 JSON */
    public void setGateRules(String gateRules) { this.gateRules = gateRules; }

    /** 获取样例用例 JSON。 @return 样例用例 JSON */
    public String getCases() { return cases; }

    /** 设置样例用例 JSON。 @param cases 样例用例 JSON */
    public void setCases(String cases) { this.cases = cases; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取展示时间。 @return 展示时间 */
    public String getCreatedAt() { return createdAt; }

    /** 设置展示时间。 @param createdAt 展示时间 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
