package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 教学学生数据对象，对应表 {@code teaching_student}。
 *
 * <p>风险等级不落库，由掌握度实时判定（低于 65 为高、65~75 为中），
 * 这样预警名单始终与学生掌握度一致，避免“标签过期”问题。</p>
 */
@TableName("teaching_student")
public class TeachingStudentDO extends BaseDO {

    /** 学生 ID，主键（如 S-01）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 学生姓名。 */
    private String name;

    /** 所属班级 ID。 */
    private String classId;

    /** 所属班级名称（冗余，避免列表查询关联）。 */
    private String className;

    /** 当前掌握度（百分制）。 */
    private Double mastery;

    /** 预警原因（最近一次学情诊断结论）。 */
    private String riskReason;

    /** 最近活跃时间展示串。 */
    private String lastActive;

    /** 目标岗位。 */
    private String targetPosition;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getClassId() { return classId; }

    public void setClassId(String classId) { this.classId = classId; }

    public String getClassName() { return className; }

    public void setClassName(String className) { this.className = className; }

    public Double getMastery() { return mastery; }

    public void setMastery(Double mastery) { this.mastery = mastery; }

    public String getRiskReason() { return riskReason; }

    public void setRiskReason(String riskReason) { this.riskReason = riskReason; }

    public String getLastActive() { return lastActive; }

    public void setLastActive(String lastActive) { this.lastActive = lastActive; }

    public String getTargetPosition() { return targetPosition; }

    public void setTargetPosition(String targetPosition) { this.targetPosition = targetPosition; }
}
