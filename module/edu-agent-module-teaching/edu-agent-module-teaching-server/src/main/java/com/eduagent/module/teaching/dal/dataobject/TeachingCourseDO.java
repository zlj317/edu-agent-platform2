package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 教学课程数据对象，对应表 {@code teaching_course}。
 *
 * <p>供智能备课工作台的课程下拉与章节信息使用。</p>
 */
@TableName("teaching_course")
public class TeachingCourseDO extends BaseDO {

    /** 课程 ID，主键（如 nc）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 课程名称。 */
    private String name;

    /** 授课班级。 */
    private String classes;

    /** 章节数。 */
    private Integer chapters;

    /** 当前教学重点。 */
    private String focus;

    /** 列表排序号。 */
    private Integer sortOrder;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getClasses() { return classes; }

    public void setClasses(String classes) { this.classes = classes; }

    public Integer getChapters() { return chapters; }

    public void setChapters(Integer chapters) { this.chapters = chapters; }

    public String getFocus() { return focus; }

    public void setFocus(String focus) { this.focus = focus; }

    public Integer getSortOrder() { return sortOrder; }

    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
