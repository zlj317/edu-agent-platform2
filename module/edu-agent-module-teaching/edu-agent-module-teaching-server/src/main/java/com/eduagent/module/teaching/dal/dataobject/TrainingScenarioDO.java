package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 实训场景数据对象，对应表 {@code training_scenario}。
 *
 * <p>分步对话与评分量表以 JSON 存储，读取后由转换器还原为接口结构。</p>
 */
@TableName("training_scenario")
public class TrainingScenarioDO extends BaseDO {

    /** 场景 ID，主键（如 SC-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 场景标题。 */
    private String title;

    /** 学员扮演角色。 */
    private String roleName;

    /** 实训地点。 */
    private String scene;

    /** 场景背景描述。 */
    private String background;

    /** 难度：入门 / 进阶。 */
    private String difficulty;

    /** 预计时长（分钟）。 */
    private Integer minutes;

    /** 考察技能，英文逗号分隔。 */
    private String skills;

    /** 对方开场白。 */
    private String opening;

    /** 分步对话 JSON（title/reply/prompt）。 */
    private String stepsJson;

    /** 评分量表 JSON（dimensions）。 */
    private String rubricJson;

    /** 列表排序号。 */
    private Integer sortOrder;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }

    public void setTitle(String title) { this.title = title; }

    public String getRoleName() { return roleName; }

    public void setRoleName(String roleName) { this.roleName = roleName; }

    public String getScene() { return scene; }

    public void setScene(String scene) { this.scene = scene; }

    public String getBackground() { return background; }

    public void setBackground(String background) { this.background = background; }

    public String getDifficulty() { return difficulty; }

    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public Integer getMinutes() { return minutes; }

    public void setMinutes(Integer minutes) { this.minutes = minutes; }

    public String getSkills() { return skills; }

    public void setSkills(String skills) { this.skills = skills; }

    public String getOpening() { return opening; }

    public void setOpening(String opening) { this.opening = opening; }

    public String getStepsJson() { return stepsJson; }

    public void setStepsJson(String stepsJson) { this.stepsJson = stepsJson; }

    public String getRubricJson() { return rubricJson; }

    public void setRubricJson(String rubricJson) { this.rubricJson = rubricJson; }

    public Integer getSortOrder() { return sortOrder; }

    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
