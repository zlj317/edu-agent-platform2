package com.eduagent.module.agent.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.agent.dal.dataobject.PromptTemplateDO;
import com.eduagent.module.agent.dal.dataobject.PromptVersionDO;
import com.eduagent.module.agent.dal.mapper.PromptTemplateMapper;
import com.eduagent.module.agent.dal.mapper.PromptVersionMapper;
import com.eduagent.module.agent.enums.PromptVersionStatusEnum;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Prompt 管理器：承载模板与版本的多 Mapper 组合、版本选择与模板渲染。
 *
 * <p>Service 通过本管理器读取模板 / 版本链，避免在 Service 中散落多表查询逻辑；
 * 模板渲染用于运行时按变量生成最终提示词。</p>
 */
@Component
public class PromptManager {

    /** Prompt 模板 Mapper。 */
    private final PromptTemplateMapper templateMapper;

    /** Prompt 版本 Mapper。 */
    private final PromptVersionMapper versionMapper;

    /**
     * 构造函数，注入模板与版本 Mapper。
     *
     * @param templateMapper 模板 Mapper
     * @param versionMapper  版本 Mapper
     */
    public PromptManager(PromptTemplateMapper templateMapper, PromptVersionMapper versionMapper) {
        this.templateMapper = templateMapper;
        this.versionMapper = versionMapper;
    }

    /**
     * 查询全部 Prompt 模板，按 ID 升序。
     *
     * @return 模板 DO 列表
     */
    public List<PromptTemplateDO> listTemplates() {
        return templateMapper.selectList(new LambdaQueryWrapper<PromptTemplateDO>()
                .orderByAsc(PromptTemplateDO::getId));
    }

    /**
     * 统计各模板的版本数量。
     *
     * @return Prompt ID → 版本数量映射
     */
    public Map<String, Long> countVersionsByPrompt() {
        return versionMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(PromptVersionDO::getPromptId, Collectors.counting()));
    }

    /**
     * 新增 Prompt 版本。
     *
     * @param version 版本 DO
     */
    public void insertVersion(PromptVersionDO version) {
        versionMapper.insert(version);
    }

    /**
     * 按主键更新 Prompt 版本。
     *
     * @param version 版本 DO
     */
    public void updateVersion(PromptVersionDO version) {
        versionMapper.updateById(version);
    }

    /**
     * 按主键更新 Prompt 模板。
     *
     * @param template 模板 DO
     */
    public void updateTemplate(PromptTemplateDO template) {
        templateMapper.updateById(template);
    }

    /**
     * 按 ID 查询 Prompt 模板，不存在时抛出异常。
     *
     * @param id Prompt ID
     * @return Prompt 模板 DO
     * @throws IllegalArgumentException Prompt 不存在时抛出
     */
    public PromptTemplateDO findTemplate(String id) {
        PromptTemplateDO template = templateMapper.selectById(id);
        if (template == null) {
            throw new IllegalArgumentException("Prompt 不存在: " + id);
        }
        return template;
    }

    /**
     * 查询指定 Prompt 的版本链，按 sort 升序。
     *
     * @param promptId Prompt ID
     * @return 版本 DO 列表
     */
    public List<PromptVersionDO> listVersions(String promptId) {
        return versionMapper.selectList(new LambdaQueryWrapper<PromptVersionDO>()
                .eq(PromptVersionDO::getPromptId, promptId)
                .orderByAsc(PromptVersionDO::getSort));
    }

    /**
     * 按版本号选择版本，不存在时抛出异常。
     *
     * @param promptId Prompt ID
     * @param version  版本号
     * @return 版本 DO
     * @throws IllegalArgumentException 版本不存在时抛出
     */
    public PromptVersionDO selectVersion(String promptId, String version) {
        for (PromptVersionDO item : listVersions(promptId)) {
            if (item.getVersion().equals(version)) {
                return item;
            }
        }
        throw new IllegalArgumentException("版本不存在: " + version);
    }

    /**
     * 选择当前线上版本：优先灰度版本，其次 active 版本，最后取最新版本。
     *
     * @param promptId Prompt ID
     * @return 线上版本 DO；无版本时返回 null
     */
    public PromptVersionDO selectOnlineVersion(String promptId) {
        List<PromptVersionDO> versions = listVersions(promptId);
        PromptVersionDO active = null;
        for (PromptVersionDO item : versions) {
            if (PromptVersionStatusEnum.GRAY.getCode().equals(item.getStatus())) {
                return item;
            }
            if (PromptVersionStatusEnum.ACTIVE.getCode().equals(item.getStatus())) {
                active = item;
            }
        }
        if (active != null) {
            return active;
        }
        return versions.isEmpty() ? null : versions.get(versions.size() - 1);
    }

    /**
     * 渲染提示词模板：把 {tenant_name}、{domain}、{glossary}、{context_blocks}、{question}
     * 替换为运行时变量，未提供的变量置为空串。
     *
     * @param promptId  Prompt ID
     * @param variables 变量表
     * @return 渲染后的提示词；Prompt 无版本时返回空串
     */
    public String render(String promptId, Map<String, String> variables) {
        PromptVersionDO version = selectOnlineVersion(promptId);
        if (version == null || version.getContent() == null) {
            return "";
        }
        String content = version.getContent();
        Map<String, String> vars = variables == null ? Map.of() : variables;
        content = content.replace("{tenant_name}", vars.getOrDefault("tenant_name", ""));
        content = content.replace("{domain}", vars.getOrDefault("domain", ""));
        content = content.replace("{glossary}", vars.getOrDefault("glossary", ""));
        content = content.replace("{context_blocks}", vars.getOrDefault("context_blocks", ""));
        content = content.replace("{question}", vars.getOrDefault("question", ""));
        return content;
    }
}
