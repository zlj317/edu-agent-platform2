package com.eduagent.module.teaching.service.impl;

import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentGradeRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperReqVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentPaperRespVO;
import com.eduagent.module.teaching.controller.admin.vo.AssessmentWorkspaceRespVO;
import com.eduagent.module.teaching.convert.TeachingConvert;
import com.eduagent.module.teaching.dal.dataobject.AssessmentPaperDO;
import com.eduagent.module.teaching.dal.dataobject.AssessmentQuestionDO;
import com.eduagent.module.teaching.dal.dataobject.AssessmentResultDO;
import com.eduagent.module.teaching.dal.dataobject.TeachingKnowledgePointDO;
import com.eduagent.module.teaching.enums.AssessmentPaperStatusEnum;
import com.eduagent.module.teaching.manager.ContentManager;
import com.eduagent.module.teaching.manager.TeachingAnalyticsManager;
import com.eduagent.module.teaching.service.AssessmentService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 智能组卷服务实现：工作台指标由题库、试卷与批改结果实时聚合；
 * 组卷与批改委托 {@link ContentManager}，结果全部落库。
 */
@Service
public class AssessmentServiceImpl implements AssessmentService {

    /** 最近试卷展示条数。 */
    private static final int RECENT_LIMIT = 3;

    /** 内容管理器。 */
    private final ContentManager contentManager;

    /** 学情分析管理器。 */
    private final TeachingAnalyticsManager analyticsManager;

    /**
     * 构造函数，注入依赖。
     *
     * @param contentManager   内容管理器
     * @param analyticsManager 学情分析管理器
     */
    public AssessmentServiceImpl(ContentManager contentManager, TeachingAnalyticsManager analyticsManager) {
        this.contentManager = contentManager;
        this.analyticsManager = analyticsManager;
    }

    /**
     * 查询组卷工作台数据。
     *
     * @return 工作台数据
     */
    @Override
    public AssessmentWorkspaceRespVO workspace() {
        List<AssessmentQuestionDO> bank = contentManager.findQuestionBank();
        List<AssessmentPaperDO> papers = contentManager.findPapers();
        List<AssessmentResultDO> results = contentManager.findAssessmentResults();
        Set<String> gradedPaperIds = results.stream().map(AssessmentResultDO::getPaperId).collect(Collectors.toSet());

        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        LocalDateTime prevMonthStart = LocalDate.now().minusMonths(1).withDayOfMonth(1).atStartOfDay();
        long bankThisMonth = bank.stream().filter(q -> q.getCreateTime() != null
                && q.getCreateTime().isAfter(monthStart)).count();
        long monthPapers = papers.stream().filter(p -> p.getCreateTime() != null
                && p.getCreateTime().isAfter(monthStart)).count();
        long prevMonthPapers = papers.stream().filter(p -> p.getCreateTime() != null
                && p.getCreateTime().isAfter(prevMonthStart) && p.getCreateTime().isBefore(monthStart)).count();
        double accuracy = TeachingConvert.round1(results.stream().filter(r -> r.getAccuracy() != null)
                .mapToDouble(AssessmentResultDO::getAccuracy).average().orElse(0.0));
        long pending = papers.stream().filter(p -> !gradedPaperIds.contains(p.getId())).count();
        long highError = results.stream().filter(r -> r.getScore() != null && r.getScore() < 70).count();

        List<AssessmentWorkspaceRespVO.Kpi> kpis = List.of(
                new AssessmentWorkspaceRespVO.Kpi("题库题目", String.valueOf(bank.size()), "道",
                        "+" + bankThisMonth + " 本月", "up"),
                new AssessmentWorkspaceRespVO.Kpi("本月组卷", String.valueOf(monthPapers), "份",
                        signed(monthPapers - prevMonthPapers) + " 较上月", "up"),
                new AssessmentWorkspaceRespVO.Kpi("自动批改", String.valueOf(results.size()), "份",
                        "准确率 " + accuracy + "%", "up"),
                new AssessmentWorkspaceRespVO.Kpi("待讲评", String.valueOf(pending), "份",
                        highError + " 份高错率", "warn"));

        // 知识点分布：题目数由题库实时分组，掌握度取最近一周快照
        List<TeachingKnowledgePointDO> heatPoints = analyticsManager.findHeatKnowledgePoints();
        Map<String, Integer> questionCount = new LinkedHashMap<>();
        bank.forEach(q -> questionCount.merge(q.getKnowledge(), 1, Integer::sum));
        Map<String, Double> mastery = analyticsManager.latestMasteryByKnowledgePoint();
        List<AssessmentWorkspaceRespVO.KnowledgePoint> knowledgePoints = heatPoints.stream()
                .map(p -> new AssessmentWorkspaceRespVO.KnowledgePoint(p.getName(),
                        questionCount.getOrDefault(p.getName(), 0),
                        TeachingConvert.round0(mastery.getOrDefault(p.getName(), 0.0))))
                .toList();

        // 难度配比：按题库实际题量计算占比
        List<AssessmentWorkspaceRespVO.Difficulty> difficulties = new ArrayList<>();
        String[] labels = {"基础", "进阶", "挑战"};
        String[] colors = {"brand", "violet", "amber"};
        for (int i = 0; i < labels.length; i++) {
            // 先取出当前难度标签，避免在 lambda 中引用非 effectively-final 的循环变量
            String label = labels[i];
            int count = (int) bank.stream().filter(q -> label.equals(q.getDifficulty())).count();
            int ratio = bank.isEmpty() ? 0 : TeachingConvert.round0(count * 100.0 / bank.size());
            difficulties.add(new AssessmentWorkspaceRespVO.Difficulty(label, ratio, colors[i]));
        }

        Map<String, List<AssessmentResultDO>> resultByPaper = results.stream()
                .collect(Collectors.groupingBy(AssessmentResultDO::getPaperId));
        List<AssessmentWorkspaceRespVO.Recent> recent = papers.stream().limit(RECENT_LIMIT)
                .map(p -> {
                    List<AssessmentResultDO> paperResults = resultByPaper.getOrDefault(p.getId(), List.of());
                    double avg = paperResults.stream().filter(r -> r.getScore() != null)
                            .mapToInt(AssessmentResultDO::getScore).average().orElse(0.0);
                    String status = paperResults.isEmpty()
                            ? AssessmentPaperStatusEnum.PENDING.getLabel()
                            : AssessmentPaperStatusEnum.GRADED.getLabel();
                    int count = p.getQuestionCount() == null ? 0 : p.getQuestionCount();
                    return new AssessmentWorkspaceRespVO.Recent(p.getTitle(), count,
                            TeachingConvert.round1(avg), TeachingConvert.displayTime(p.getCreateTime()), status);
                })
                .toList();

        AssessmentWorkspaceRespVO.Stats stats = new AssessmentWorkspaceRespVO.Stats(bank.size(),
                papers.size(), results.size(), accuracy);
        return new AssessmentWorkspaceRespVO(kpis, knowledgePoints, difficulties, recent, stats);
    }

    /**
     * 生成试卷并落库。
     *
     * @param req   组卷参数
     * @param actor 操作人
     * @return 试卷结构
     */
    @Override
    public AssessmentPaperRespVO paper(AssessmentPaperReqVO req, String actor) {
        return contentManager.generatePaper(req, actor);
    }

    /**
     * 批改试卷并落库。
     *
     * @param req   批改参数
     * @param actor 操作人
     * @return 批改结果
     */
    @Override
    public AssessmentGradeRespVO grade(AssessmentGradeReqVO req, String actor) {
        return contentManager.grade(req, actor);
    }

    /**
     * 带符号的整数差异文案。
     *
     * @param value 差值
     * @return 形如 +2 / -1 的文案
     */
    private String signed(long value) {
        return (value >= 0 ? "+" : "") + value;
    }
}
