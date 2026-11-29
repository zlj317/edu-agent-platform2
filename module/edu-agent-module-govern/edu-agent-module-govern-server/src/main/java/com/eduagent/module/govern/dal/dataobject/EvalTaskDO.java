package com.eduagent.module.govern.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 评测任务定义（数据集资产）数据对象，对应表 {@code eval_task}。
 *
 * <p>评测中心的数据集列表与发起评测时的下拉选项均读取本表；历史运行结果存放在
 * {@code eval_run}。该表只承载“评测什么”的静态定义，不存放任何指标数值，
 * 因此初始化时灌入数据集定义不会造成指标造假。</p>
 */
@TableName("eval_task")
public class EvalTaskDO extends BaseDO {

    /** 任务（数据集）ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 数据集名称。 */
    private String name;

    /** 数据集类型：问答评测 / 安全评测 / 评分评测 / 工具评测 / 上下文评测。 */
    private String type;

    /** 数据集说明。 */
    private String description;

    /** 用例数量。 */
    private Integer cases;

    /** 数据集版本号。 */
    private String version;

    /** 维护人。 */
    private String owner;

    /** 评测维度，JSON 数组字符串。 */
    private String dimensions;

    /** 场景标签，JSON 数组字符串。 */
    private String labels;

    /** 难度分布，JSON 对象字符串（易/中/难）。 */
    private String difficulty;

    /** 状态：已就绪 / 构建中。 */
    private String status;

    /** 展示用创建时间（yyyy-MM-dd HH:mm）。 */
    private String createdAt;

    /** 获取任务 ID。 @return 任务 ID */
    public String getId() { return id; }

    /** 设置任务 ID。 @param id 任务 ID */
    public void setId(String id) { this.id = id; }

    /** 获取数据集名称。 @return 数据集名称 */
    public String getName() { return name; }

    /** 设置数据集名称。 @param name 数据集名称 */
    public void setName(String name) { this.name = name; }

    /** 获取数据集类型。 @return 数据集类型 */
    public String getType() { return type; }

    /** 设置数据集类型。 @param type 数据集类型 */
    public void setType(String type) { this.type = type; }

    /** 获取数据集说明。 @return 数据集说明 */
    public String getDescription() { return description; }

    /** 设置数据集说明。 @param description 数据集说明 */
    public void setDescription(String description) { this.description = description; }

    /** 获取用例数量。 @return 用例数量 */
    public Integer getCases() { return cases; }

    /** 设置用例数量。 @param cases 用例数量 */
    public void setCases(Integer cases) { this.cases = cases; }

    /** 获取版本号。 @return 版本号 */
    public String getVersion() { return version; }

    /** 设置版本号。 @param version 版本号 */
    public void setVersion(String version) { this.version = version; }

    /** 获取维护人。 @return 维护人 */
    public String getOwner() { return owner; }

    /** 设置维护人。 @param owner 维护人 */
    public void setOwner(String owner) { this.owner = owner; }

    /** 获取评测维度 JSON。 @return 评测维度 JSON */
    public String getDimensions() { return dimensions; }

    /** 设置评测维度 JSON。 @param dimensions 评测维度 JSON */
    public void setDimensions(String dimensions) { this.dimensions = dimensions; }

    /** 获取场景标签 JSON。 @return 场景标签 JSON */
    public String getLabels() { return labels; }

    /** 设置场景标签 JSON。 @param labels 场景标签 JSON */
    public void setLabels(String labels) { this.labels = labels; }

    /** 获取难度分布 JSON。 @return 难度分布 JSON */
    public String getDifficulty() { return difficulty; }

    /** 设置难度分布 JSON。 @param difficulty 难度分布 JSON */
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    /** 获取状态。 @return 状态 */
    public String getStatus() { return status; }

    /** 设置状态。 @param status 状态 */
    public void setStatus(String status) { this.status = status; }

    /** 获取展示时间。 @return 展示时间 */
    public String getCreatedAt() { return createdAt; }

    /** 设置展示时间。 @param createdAt 展示时间 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
