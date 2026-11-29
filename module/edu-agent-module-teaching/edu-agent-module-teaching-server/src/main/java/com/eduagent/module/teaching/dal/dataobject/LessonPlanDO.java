package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 教案数据对象，对应表 {@code lesson_plan}。
 *
 * <p>教案正文（目标、重难点、课时阶段、分层任务、资源、板书、作业、AI 提示）
 * 以 JSON 整体持久化，备课工作台的统计与最近记录均由本表聚合。</p>
 */
@TableName("lesson_plan")
public class LessonPlanDO extends BaseDO {

    /** 教案 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 教案标题。 */
    private String title;

    /** 教学模板名称。 */
    private String template;

    /** 授课班级。 */
    private String className;

    /** 课时（分钟）。 */
    private Integer minutes;

    /** 课程名称。 */
    private String course;

    /** 教学主题。 */
    private String topic;

    /** 教学重点。 */
    private String focus;

    /** 状态：已采用 / 待确认。 */
    private String status;

    /** 配套资源数量。 */
    private Integer resourceCount;

    /** 教案正文 JSON。 */
    private String contentJson;

    /** 生成时间展示串。 */
    private String generatedAt;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }

    public void setTitle(String title) { this.title = title; }

    public String getTemplate() { return template; }

    public void setTemplate(String template) { this.template = template; }

    public String getClassName() { return className; }

    public void setClassName(String className) { this.className = className; }

    public Integer getMinutes() { return minutes; }

    public void setMinutes(Integer minutes) { this.minutes = minutes; }

    public String getCourse() { return course; }

    public void setCourse(String course) { this.course = course; }

    public String getTopic() { return topic; }

    public void setTopic(String topic) { this.topic = topic; }

    public String getFocus() { return focus; }

    public void setFocus(String focus) { this.focus = focus; }

    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }

    public Integer getResourceCount() { return resourceCount; }

    public void setResourceCount(Integer resourceCount) { this.resourceCount = resourceCount; }

    public String getContentJson() { return contentJson; }

    public void setContentJson(String contentJson) { this.contentJson = contentJson; }

    public String getGeneratedAt() { return generatedAt; }

    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
}
