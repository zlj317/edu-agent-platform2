package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 教学干预方案数据对象，对应表 {@code intervention_plan}。
 *
 * <p>每次生成干预方案都会落一条记录，包含步骤明细 JSON 与预期效果，
 * 便于后续跟踪方案执行与效果复盘。</p>
 */
@TableName("intervention_plan")
public class InterventionPlanDO extends BaseDO {

    /** 方案 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 目标班级名称。 */
    private String targetName;

    /** 聚焦知识点。 */
    private String focus;

    /** 方案标题。 */
    private String title;

    /** 方案摘要。 */
    private String summary;

    /** 步骤明细 JSON（step/title/detail/owner/eta）。 */
    private String stepsJson;

    /** 预期掌握度提升展示值。 */
    private String expectedMastery;

    /** 预期预警人数变化展示值。 */
    private String expectedRisk;

    /** 预期投入课时展示值。 */
    private String expectedHours;

    /** 生成时间展示串。 */
    private String generatedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getTargetName() { return targetName; }

    public void setTargetName(String targetName) { this.targetName = targetName; }

    public String getFocus() { return focus; }

    public void setFocus(String focus) { this.focus = focus; }

    public String getTitle() { return title; }

    public void setTitle(String title) { this.title = title; }

    public String getSummary() { return summary; }

    public void setSummary(String summary) { this.summary = summary; }

    public String getStepsJson() { return stepsJson; }

    public void setStepsJson(String stepsJson) { this.stepsJson = stepsJson; }

    public String getExpectedMastery() { return expectedMastery; }

    public void setExpectedMastery(String expectedMastery) { this.expectedMastery = expectedMastery; }

    public String getExpectedRisk() { return expectedRisk; }

    public void setExpectedRisk(String expectedRisk) { this.expectedRisk = expectedRisk; }

    public String getExpectedHours() { return expectedHours; }

    public void setExpectedHours(String expectedHours) { this.expectedHours = expectedHours; }

    public String getGeneratedAt() { return generatedAt; }

    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
}
