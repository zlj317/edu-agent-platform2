package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * 创建开放 API Key 请求 VO。
 *
 * @param name   应用名称
 * @param scopes 授权范围，如 chat:write、kb:read
 */
public record ApiKeyCreateReqVO(String name, List<String> scopes) {
}
