package com.eduagent.module.agent.convert;

import com.eduagent.module.agent.controller.admin.vo.PromptGrayVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptVersionRespVO;
import com.eduagent.module.agent.dal.dataobject.PromptTemplateDO;
import com.eduagent.module.agent.dal.dataobject.PromptVersionDO;

import java.util.List;

/**
 * Prompt 对象转换器：DO → VO（手写转换，字段名与旧版 JSON 保持一致）。
 */
public final class PromptConvert {

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private PromptConvert() {
    }

    /**
     * 转换为 Prompt 视图。
     *
     * @param template     Prompt 模板 DO
     * @param versions     版本链，列表接口传 null
     * @param versionCount 版本数量，详情接口传 null
     * @return Prompt 视图
     */
    public static PromptRespVO toResp(PromptTemplateDO template, List<PromptVersionRespVO> versions,
                                      Integer versionCount) {
        PromptGrayVO gray = new PromptGrayVO(template.getGrayVersion(), template.getGrayPercent(),
                template.getGrayTarget(), template.getGrayWinner(), template.getGrayAutoRollback(),
                template.getGrayEvalScore());
        return new PromptRespVO(template.getId(), template.getName(), template.getScene(),
                template.getOwner(), template.getAgentName(), template.getDescription(),
                template.getStatus(), template.getCurrentVersion(), versions, template.getUsage30d(),
                template.getCitationCoverage(), template.getDislikeRate(), template.getAvgTokens(),
                template.getEvalScore(), gray, template.getUpdatedAt(), template.getNacosKey(),
                template.getHotReloadSeconds(), versionCount);
    }

    /**
     * 转换为 Prompt 版本视图。
     *
     * @param version 版本 DO
     * @return 版本视图
     */
    public static PromptVersionRespVO toVersionResp(PromptVersionDO version) {
        return new PromptVersionRespVO(version.getVersion(), version.getStatus(), version.getAuthor(),
                version.getCreatedAt(), version.getNote(), version.getEvalScore(), version.getContent(),
                version.getTokens());
    }
}
