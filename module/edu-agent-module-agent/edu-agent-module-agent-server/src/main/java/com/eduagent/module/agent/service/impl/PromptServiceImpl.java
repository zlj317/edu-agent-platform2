package com.eduagent.module.agent.service.impl;

import com.eduagent.module.agent.controller.admin.vo.PromptDiffRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptOptionRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptSaveVersionReqVO;
import com.eduagent.module.agent.controller.admin.vo.PromptVersionRespVO;
import com.eduagent.module.agent.convert.PromptConvert;
import com.eduagent.module.agent.dal.dataobject.PromptTemplateDO;
import com.eduagent.module.agent.dal.dataobject.PromptVersionDO;
import com.eduagent.module.agent.enums.PromptVersionStatusEnum;
import com.eduagent.module.agent.manager.PromptManager;
import com.eduagent.module.agent.service.PromptService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Prompt 中心服务实现：模板、版本与灰度发布全部落 MySQL。
 *
 * <p>关键规则与旧实现一致：同一 Prompt 同一时刻只有一个 active 版本；灰度比例 &lt; 100 时
 * 目标版本为 gray、原 active 版本保持在线；回滚先归档全部版本再激活目标版本。</p>
 */
@Service
public class PromptServiceImpl implements PromptService {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Prompt 管理器。 */
    private final PromptManager promptManager;

    /**
     * 构造函数，注入 Prompt 管理器。
     *
     * @param promptManager Prompt 管理器
     */
    public PromptServiceImpl(PromptManager promptManager) {
        this.promptManager = promptManager;
    }

    /**
     * 查询 Prompt 列表：一次性统计各模板版本数量，避免循环查库。
     *
     * @return Prompt 列表
     */
    @Override
    public List<PromptRespVO> list() {
        Map<String, Long> counts = promptManager.countVersionsByPrompt();
        return promptManager.listTemplates().stream()
                .map(t -> PromptConvert.toResp(t, null, counts.getOrDefault(t.getId(), 0L).intValue()))
                .toList();
    }

    /**
     * 查询 Prompt 下拉选项。
     *
     * @return 精简选项列表
     */
    @Override
    public List<PromptOptionRespVO> options() {
        return promptManager.listTemplates().stream()
                .map(t -> new PromptOptionRespVO(t.getId(), t.getName(), t.getCurrentVersion(),
                        t.getScene()))
                .toList();
    }

    /**
     * 查询 Prompt 详情（含版本链）。
     *
     * @param id Prompt ID
     * @return Prompt 详情
     */
    @Override
    public PromptRespVO detail(String id) {
        PromptTemplateDO template = promptManager.findTemplate(id);
        List<PromptVersionRespVO> versions = promptManager.listVersions(id).stream()
                .map(PromptConvert::toVersionResp)
                .toList();
        return PromptConvert.toResp(template, versions, null);
    }

    /**
     * 保存新草稿版本：在当前最新版本号上 +1，不改变线上生效版本。
     *
     * @param id       Prompt ID
     * @param req      请求参数
     * @param author   作者
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建版本
     */
    @Override
    public PromptVersionRespVO saveVersion(String id, PromptSaveVersionReqVO req, String author,
                                           String tenantId, String actor) {
        PromptTemplateDO template = promptManager.findTemplate(id);
        List<PromptVersionDO> versions = promptManager.listVersions(id);
        PromptVersionDO latest = versions.isEmpty() ? null : versions.get(versions.size() - 1);
        // 版本号以链尾（最新保存）版本为基准递增
        int next = latest == null ? 1 : Integer.parseInt(latest.getVersion().substring(1)) + 1;
        String version = "v" + next;
        String now = LocalDateTime.now().format(TS);
        PromptVersionDO created = new PromptVersionDO();
        created.setId(id + "-" + version);
        created.setPromptId(id);
        created.setVersion(version);
        created.setStatus(PromptVersionStatusEnum.DRAFT.getCode());
        created.setAuthor(author);
        created.setCreatedAt(now);
        created.setNote(req == null || req.note() == null ? "控制台保存草稿" : req.note());
        created.setEvalScore(0.0);
        // 正文缺省沿用最新版本正文
        created.setContent(req == null || req.content() == null
                ? (latest == null ? "" : latest.getContent()) : req.content());
        created.setTokens(tokensOf(version));
        created.setSort(latest == null ? 1 : latest.getSort() + 1);
        created.setCreator(actor);
        created.setUpdater(actor);
        promptManager.insertVersion(created);
        // 同步模板更新时间
        template.setUpdatedAt(now);
        template.setUpdater(actor);
        promptManager.updateTemplate(template);
        return PromptConvert.toVersionResp(created);
    }

    /**
     * 发布指定版本：按灰度比例决定全量生效或灰度分流。
     *
     * @param id          Prompt ID
     * @param version     版本号
     * @param grayPercent 灰度比例
     * @param target      分流策略
     * @param tenantId    租户 ID
     * @param actor       操作人
     * @return 更新后的 Prompt 详情
     */
    @Override
    public PromptRespVO publish(String id, String version, int grayPercent, String target,
                                String tenantId, String actor) {
        PromptTemplateDO template = promptManager.findTemplate(id);
        List<PromptVersionDO> versions = promptManager.listVersions(id);
        PromptVersionDO targetVersion = promptManager.selectVersion(id, version);
        // 状态流转第一步：当前 active / gray 版本全部归档
        for (PromptVersionDO item : versions) {
            if (PromptVersionStatusEnum.isOnline(item.getStatus())) {
                item.setStatus(PromptVersionStatusEnum.ARCHIVED.getCode());
                item.setUpdater(actor);
                promptManager.updateVersion(item);
            }
        }
        if (grayPercent >= 100) {
            // 全量发布：目标版本置为 active，清空灰度配置
            targetVersion.setStatus(PromptVersionStatusEnum.ACTIVE.getCode());
            template.setCurrentVersion(version);
            template.setStatus("已发布");
            template.setGrayVersion(null);
            template.setGrayPercent(0);
            template.setGrayTarget("全量发布");
            template.setGrayWinner(version);
            template.setGrayEvalScore(targetVersion.getEvalScore());
        } else {
            // 灰度发布：目标版本置为 gray，保留 currentVersion 作为对照主版本
            targetVersion.setStatus(PromptVersionStatusEnum.GRAY.getCode());
            template.setStatus("灰度中");
            template.setGrayVersion(version);
            template.setGrayPercent(grayPercent);
            template.setGrayTarget(target == null ? "按租户 + 用户哈希分流" : target);
            template.setGrayWinner(template.getCurrentVersion());
            template.setGrayEvalScore(targetVersion.getEvalScore());
        }
        targetVersion.setUpdater(actor);
        promptManager.updateVersion(targetVersion);
        template.setUpdatedAt(LocalDateTime.now().format(TS));
        template.setUpdater(actor);
        promptManager.updateTemplate(template);
        return detail(id);
    }

    /**
     * 回滚到指定历史版本：所有版本先归档，再把目标版本置为 active。
     *
     * @param id       Prompt ID
     * @param version  目标版本号
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的 Prompt 详情
     */
    @Override
    public PromptRespVO rollback(String id, String version, String tenantId, String actor) {
        PromptTemplateDO template = promptManager.findTemplate(id);
        List<PromptVersionDO> versions = promptManager.listVersions(id);
        PromptVersionDO target = promptManager.selectVersion(id, version);
        for (PromptVersionDO item : versions) {
            item.setStatus(PromptVersionStatusEnum.ARCHIVED.getCode());
            item.setUpdater(actor);
            promptManager.updateVersion(item);
        }
        target.setStatus(PromptVersionStatusEnum.ACTIVE.getCode());
        target.setUpdater(actor);
        promptManager.updateVersion(target);
        template.setCurrentVersion(version);
        template.setStatus("已发布");
        template.setGrayVersion(null);
        template.setGrayPercent(0);
        template.setGrayTarget("已回滚");
        template.setGrayWinner(version);
        template.setGrayEvalScore(target.getEvalScore());
        template.setUpdatedAt(LocalDateTime.now().format(TS));
        template.setUpdater(actor);
        promptManager.updateTemplate(template);
        return detail(id);
    }

    /**
     * 计算两个版本的行级差异（基于最长公共子序列）。
     *
     * @param id   Prompt ID
     * @param from 起始版本号
     * @param to   目标版本号
     * @return 差异结果
     */
    @Override
    public PromptDiffRespVO diff(String id, String from, String to) {
        promptManager.findTemplate(id);
        PromptVersionDO a = promptManager.selectVersion(id, from);
        PromptVersionDO b = promptManager.selectVersion(id, to);
        // 按行切分；split(..., -1) 保留末尾空行
        List<String> left = List.of(String.valueOf(a.getContent()).split("\n", -1));
        List<String> right = List.of(String.valueOf(b.getContent()).split("\n", -1));
        // lcs[i][j] 表示 left[i..] 与 right[j..] 的最长公共子序列长度
        int[][] lcs = new int[left.size() + 1][right.size() + 1];
        for (int i = left.size() - 1; i >= 0; i--) {
            for (int j = right.size() - 1; j >= 0; j--) {
                lcs[i][j] = left.get(i).equals(right.get(j))
                        ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        List<PromptDiffRespVO.Line> lines = new ArrayList<>();
        int i = 0;
        int j = 0;
        int added = 0;
        int removed = 0;
        while (i < left.size() && j < right.size()) {
            if (left.get(i).equals(right.get(j))) {
                lines.add(new PromptDiffRespVO.Line("same", left.get(i), i + 1, j + 1));
                i++;
                j++;
            } else if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                lines.add(new PromptDiffRespVO.Line("del", left.get(i), i + 1, null));
                removed++;
                i++;
            } else {
                lines.add(new PromptDiffRespVO.Line("add", right.get(j), null, j + 1));
                added++;
                j++;
            }
        }
        while (i < left.size()) {
            lines.add(new PromptDiffRespVO.Line("del", left.get(i), i + 1, null));
            removed++;
            i++;
        }
        while (j < right.size()) {
            lines.add(new PromptDiffRespVO.Line("add", right.get(j), null, j + 1));
            added++;
            j++;
        }
        double aScore = a.getEvalScore() == null ? 0.0 : a.getEvalScore();
        double bScore = b.getEvalScore() == null ? 0.0 : b.getEvalScore();
        double delta = Math.round((bScore - aScore) * 1000) / 1000.0;
        return new PromptDiffRespVO(id, from, to, lines,
                new PromptDiffRespVO.Summary(added, removed, delta));
    }

    /**
     * 按版本号模拟平均 Token 数，与旧版算法保持一致。
     *
     * @param version 版本号
     * @return 平均 Token 数
     */
    private int tokensOf(String version) {
        return 620 + version.hashCode() % 180;
    }
}
