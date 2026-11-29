package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 教学班级数据对象，对应表 {@code teaching_class}。
 *
 * <p>班级的掌握度不落本表，由 {@code mastery_record} 按周快照实时聚合，
 * 保证学情总览中的班级掌握度与热力图同源一致。</p>
 */
@TableName("teaching_class")
public class TeachingClassDO extends BaseDO {

    /** 班级 ID，主键（如 C-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 班级名称（如 数控 2301）。 */
    private String name;

    /** 所属年级。 */
    private String grade;

    /** 班级人数。 */
    private Integer studentCount;

    /** 班主任 / 任课教师。 */
    private String teacher;

    /** 学期。 */
    private String term;

    /** 实训场地。 */
    private String room;

    /** 列表排序号，值越小越靠前。 */
    private Integer sortOrder;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getGrade() { return grade; }

    public void setGrade(String grade) { this.grade = grade; }

    public Integer getStudentCount() { return studentCount; }

    public void setStudentCount(Integer studentCount) { this.studentCount = studentCount; }

    public String getTeacher() { return teacher; }

    public void setTeacher(String teacher) { this.teacher = teacher; }

    public String getTerm() { return term; }

    public void setTerm(String term) { this.term = term; }

    public String getRoom() { return room; }

    public void setRoom(String room) { this.room = room; }

    public Integer getSortOrder() { return sortOrder; }

    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
