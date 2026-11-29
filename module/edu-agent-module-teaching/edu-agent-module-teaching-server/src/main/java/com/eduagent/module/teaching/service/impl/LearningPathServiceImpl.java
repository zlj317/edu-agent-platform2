package com.eduagent.module.teaching.service.impl;

import com.eduagent.module.teaching.controller.admin.vo.LearningPathOverviewRespVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanReqVO;
import com.eduagent.module.teaching.controller.admin.vo.LearningPathPlanRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.LearningPathDO;
import com.eduagent.module.teaching.dal.dataobject.LearningPathStageDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingStudentDO;
import com.eduagent.module.teaching.enums.RiskLevelEnum;
import com.eduagent.module.teaching.manager.ContentManager;
import com.eduagent.module.teaching.service.LearningPathService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 个性化学习路径服务实现：总览指标由 {@code learning_path} / {@code learning_path_stage}
 * 与 {@code teaching_student} 实时聚合，路径生成委托 {@link ContentManager} 并落库。
 */
@Service
public class LearningPathServiceImpl implements LearningPathService {

    /** 预警阈值：掌握度不高于该值需要跟进。 */
    private static final double RISK_THRESHOLD = 75.0;

    /** 内容管理器。 */
    private final ContentManager contentManager;

    /**
     * 构造函数，注入依赖。
     *
     * @param contentManager 内容管理器
     */
    public LearningPathServiceImpl(ContentManager contentManager) {
        this.contentManager = contentManager;
    }

    /**
     * 查询学习路径总览。
     *
     * @return 总览数据
     */
    @Override
    public LearningPathOverviewRespVO overview() {
        List<LearningPathDO> paths = contentManager.findLearningPaths();
        // 同一学员保留最新一条路径，避免重复生成导致列表膨胀
        Map<String, LearningPathDO> latest = new LinkedHashMap<>();
        paths.forEach(path -> latest.putIfAbsent(path.getLearner(), path));
        List<LearningPathDO> latestPaths = new ArrayList<>(latest.values());

        Map<String, TeachingStudentDO> students = contentManager.findStudents().stream()
                .collect(Collectors.toMap(TeachingStudentDO::getName, s -> s, (a, b) -> a));
        Map<String, List<LearningPathStageDO>> stageMap = contentManager.findLearningPathStages().stream()
                .collect(Collectors.groupingBy(LearningPathStageDO::getPathId));
        List<LearningPathStageDO> allStages = contentManager.findAllLearningPathStages();

        double avgProgress = latestPaths.stream().filter(p -> p.getProgress() != null)
                .mapToInt(LearningPathDO::getProgress).average().orElse(0.0);
        double stageProgress = allStages.stream().filter(s -> s.getProgress() != null)
                .mapToInt(LearningPathStageDO::getProgress).average().orElse(0.0);
        long followUp = latestPaths.stream().map(p -> students.get(p.getLearner()))
                .filter(s -> s != null && s.getMastery() != null && s.getMastery() <= RISK_THRESHOLD).count();
        long highPriority = latestPaths.stream().map(p -> students.get(p.getLearner()))
                .filter(s -> s != null && s.getMastery() != null && s.getMastery() < 65).count();

        List<LearningPathOverviewRespVO.Kpi> kpis = List.of(
                new LearningPathOverviewRespVO.Kpi("在学路径", String.valueOf(paths.size()), "条",
                        "+" + latestPaths.size() + " 人本周更新", "up"),
                new LearningPathOverviewRespVO.Kpi("平均完成度",
                        String.valueOf(TeachingConvert.round1(avgProgress)), "%", "由路径进度实时聚合", "up"),
                new LearningPathOverviewRespVO.Kpi("阶段达标率",
                        String.valueOf(TeachingConvert.round0(stageProgress)), "%", "按阶段完成度实时聚合", "up"),
                new LearningPathOverviewRespVO.Kpi("待跟进学员", String.valueOf(followUp), "人",
                        highPriority + " 人高优先", "warn"));

        List<String> targets = latestPaths.stream().map(LearningPathDO::getTarget)
                .filter(t -> t != null && !t.isBlank()).distinct().toList();
        List<LearningPathOverviewRespVO.Learner> learners = latestPaths.stream()
                .map(p -> {
                    TeachingStudentDO student = students.get(p.getLearner());
                    String risk = student == null ? RiskLevelEnum.LOW.getLabel()
                            : RiskLevelEnum.of(student.getMastery()).getLabel();
                    return new LearningPathOverviewRespVO.Learner(p.getLearner(), p.getClassName(), p.getTarget(),
                            p.getProgress(), currentStage(stageMap.getOrDefault(p.getId(), List.of())), risk,
                            TeachingConvert.relative(p.getCreateTime()));
                })
                .toList();

        // 岗位轨道：按目标岗位聚合在学人数、平均进度、周期与核心能力
        Map<String, List<LearningPathDO>> byTarget = latestPaths.stream()
                .filter(p -> p.getTarget() != null)
                .collect(Collectors.groupingBy(LearningPathDO::getTarget, LinkedHashMap::new, Collectors.toList()));
        List<LearningPathOverviewRespVO.Track> tracks = byTarget.entrySet().stream()
                .map(entry -> {
                    List<LearningPathDO> group = entry.getValue();
                    int progress = TeachingConvert.round0(group.stream().filter(p -> p.getProgress() != null)
                            .mapToInt(LearningPathDO::getProgress).average().orElse(0.0));
                    int weeks = TeachingConvert.round0(group.stream().filter(p -> p.getWeeks() != null)
                            .mapToInt(LearningPathDO::getWeeks).average().orElse(0.0));
                    String core = group.stream().map(LearningPathDO::getCoreAbility)
                            .filter(c -> c != null && !c.isBlank()).findFirst().orElse("");
                    return new LearningPathOverviewRespVO.Track(entry.getKey(), group.size(), progress, weeks, core);
                })
                .toList();
        return new LearningPathOverviewRespVO(kpis, targets, learners, tracks);
    }

    /**
     * 生成个性化学习路径并落库。
     *
     * @param req   路径参数
     * @param actor 操作人
     * @return 学习路径
     */
    @Override
    public LearningPathPlanRespVO plan(LearningPathPlanReqVO req, String actor) {
        return contentManager.generatePath(req, actor);
    }

    /**
     * 计算当前阶段：第一个未完成的阶段；全部完成时取最后一个阶段。
     *
     * @param stages 阶段列表
     * @return 当前阶段名称
     */
    private String currentStage(List<LearningPathStageDO> stages) {
        if (stages.isEmpty()) {
            return "";
        }
        return stages.stream()
                .filter(s -> s.getProgress() == null || s.getProgress() < 100)
                .map(LearningPathStageDO::getName)
                .findFirst()
                .orElse(stages.get(stages.size() - 1).getName());
    }
}
