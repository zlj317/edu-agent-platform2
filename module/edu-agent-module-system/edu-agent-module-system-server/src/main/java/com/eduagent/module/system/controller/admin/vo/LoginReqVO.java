package com.eduagent.module.system.controller.admin.vo;

/**
 * 登录请求 VO。
 *
 * @param username 登录账号
 * @param password 明文密码（演示环境）
 */
public record LoginReqVO(String username, String password) {
}
