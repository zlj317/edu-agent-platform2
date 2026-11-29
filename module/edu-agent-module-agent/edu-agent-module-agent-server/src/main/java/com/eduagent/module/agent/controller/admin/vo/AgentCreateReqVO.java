package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 新建 Agent 请求 VO。
 *
 * <p>字段为旧版请求体中的可写属性，未传字段由服务层填充默认值。</p>
 *
 * @param name        Agent 名称
 * @param code        Agent 编码
 * @param scene       业务场景
 * @param description 场景说明
 * @param modelId     绑定模型 ID
 * @param promptId    绑定 Prompt ID
 * @param kbIds       知识库 ID 列表
 * @param toolIds     工具名列表
 * @param tags        标签列表
 */
public record AgentCreateReqVO(String name, String code, String scene, String description,
                               String modelId, String promptId, List<String> kbIds,
                               List<String> toolIds, List<String> tags) {
}
