package com.eduagent.module.teaching.service.impl;

import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonGenerateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LessonWorkspaceRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.LessonPlanDO;
import com.eduagent.module.teaching.enums.LessonPlanStatusEnum;
import com.eduagent.module.teaching.enums.TeachingTemplateEnum;
import com.eduagent.module.teaching.manager.ContentManager;
import com.eduagent.module.teaching.service.LessonService;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 智能备课服务实现：工作台统计由 {@code teaching_course} / {@code lesson_plan} 实时聚合，
 * 教案生成委托 {@link ContentManager} 并写入数据库。
 */
@Service
public class LessonServiceImpl implements LessonService {

    /** 最近记录展示条数。 */
    private static final int RECENT_LIMIT = 3;

    /** 内容管理器。 */
    private final ContentManager contentManager;

    /**
     * 构造函数，注入依赖。
     *
     * @param contentManager 内容管理器
     */
    public LessonServiceImpl(ContentManager contentManager) {
        this.contentManager = contentManager;
    }

    /**
     * 查询备课工作台数据。
     *
     * @return 工作台数据
     */
    @Override
    public LessonWorkspaceRespVO workspace() {
        List<LessonWorkspaceRespVO.Course> courses = contentManager.findCourses().stream()
                .map(c -> new LessonWorkspaceRespVO.Course(c.getId(), c.getName(), c.getClasses(),
                        c.getChapters(), c.getFocus()))
                .toList();
        List<LessonWorkspaceRespVO.Template> templates = Arrays.stream(TeachingTemplateEnum.values())
                .map(t -> new LessonWorkspaceRespVO.Template(t.getId(), t.getName(), t.getDesc(), t.getTag(),
                        t.getMinutes(), t.getTone()))
                .toList();

        List<LessonPlanDO> plans = contentManager.findLessonPlans();
        LocalDateTime weekStart = LocalDate.now().with(DayOfWeek.MONDAY).atStartOfDay();
        long weekPlans = plans.stream().filter(p -> p.getCreateTime() != null
                && p.getCreateTime().isAfter(weekStart)).count();
        int avgMinutes = TeachingConvert.round0(plans.stream()
                .filter(p -> p.getMinutes() != null).mapToInt(LessonPlanDO::getMinutes).average().orElse(0));
        long adopted = plans.stream()
                .filter(p -> LessonPlanStatusEnum.ADOPTED.getLabel().equals(p.getStatus())).count();
        double adoptionRate = plans.isEmpty() ? 0.0 : TeachingConvert.round1(adopted * 100.0 / plans.size());
        int resources = plans.stream()
                .mapToInt(p -> p.getResourceCount() == null ? 0 : p.getResourceCount()).sum();
        LessonWorkspaceRespVO.Stats stats = new LessonWorkspaceRespVO.Stats(plans.size(),
                Math.toIntExact(weekPlans), avgMinutes, adoptionRate, resources);

        List<LessonWorkspaceRespVO.Recent> recent = plans.stream().limit(RECENT_LIMIT)
                .map(p -> new LessonWorkspaceRespVO.Recent(p.getTitle(), p.getTemplate(), p.getClassName(),
                        TeachingConvert.displayTime(p.getCreateTime()), p.getStatus()))
                .toList();
        return new LessonWorkspaceRespVO(courses, templates, stats, recent);
    }

    /**
     * 生成教案并落库。
     *
     * @param req   生成参数
     * @param actor 操作人
     * @return 教案结构
     */
    @Override
    public LessonGenerateRespVO generate(LessonGenerateReqVO req, String actor) {
        return contentManager.generateLesson(req, actor, LessonPlanStatusEnum.PENDING.getLabel());
    }
}
