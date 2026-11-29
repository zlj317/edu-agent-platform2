package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 学习路径阶段数据对象，对应表 {@code learning_path_stage}。
 *
 * <p>每个阶段包含周数、起始周、完成度、目标、资源与检查点，
 * 路径总览中的“阶段达标率”与当前阶段均由本表实时计算。</p>
 */
@TableName("learning_path_stage")
public class LearningPathStageDO extends BaseDO {

    /** 阶段 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 所属路径 ID。 */
    private String pathId;

    /** 阶段序号，从 1 开始。 */
    private Integer stageIndex;

    /** 阶段名称。 */
    private String name;

    /** 阶段周数。 */
    private Integer weeks;

    /** 起始周。 */
    private Integer startWeek;

    /** 阶段完成度（百分比）。 */
    private Integer progress;

    /** 阶段目标。 */
    private String goal;

    /** 学习资源 JSON 数组。 */
    private String resourcesJson;

    /** 检查点标准。 */
    private String checkpoint;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getPathId() { return pathId; }

    public void setPathId(String pathId) { this.pathId = pathId; }

    public Integer getStageIndex() { return stageIndex; }

    public void setStageIndex(Integer stageIndex) { this.stageIndex = stageIndex; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public Integer getWeeks() { return weeks; }

    public void setWeeks(Integer weeks) { this.weeks = weeks; }

    public Integer getStartWeek() { return startWeek; }

    public void setStartWeek(Integer startWeek) { this.startWeek = startWeek; }

    public Integer getProgress() { return progress; }

    public void setProgress(Integer progress) { this.progress = progress; }

    public String getGoal() { return goal; }

    public void setGoal(String goal) { this.goal = goal; }

    public String getResourcesJson() { return resourcesJson; }

    public void setResourcesJson(String resourcesJson) { this.resourcesJson = resourcesJson; }

    public String getCheckpoint() { return checkpoint; }

    public void setCheckpoint(String checkpoint) { this.checkpoint = checkpoint; }
}
