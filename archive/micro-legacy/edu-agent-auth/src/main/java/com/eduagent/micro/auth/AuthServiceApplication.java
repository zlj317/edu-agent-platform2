package com.eduagent.micro.auth;

import com.eduagent.api.HealthController;
import com.eduagent.api.web.AuthController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * 认证服务：统一登录、会话与菜单权限。
 *
 * <p>职责：微服务版中独立承载 /api/v1/auth 与 /api/v1/health，
 * 默认监听 9081 端口，由网关按前缀转发。</p>
 *
 * <p>只扫描 kernel/datasource/config/security 这些公共包，并按需 {@code @Import}
 * 本服务负责的控制器，从而避免把其它领域的控制器一并装载进本进程。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.kernel", "com.eduagent.datasource",
        "com.eduagent.api.config", "com.eduagent.api.security"
})
// 仅注册认证域与健康检查控制器，实现按领域裁剪 Spring 容器
@Import({AuthController.class, HealthController.class})
public class AuthServiceApplication {

    /**
     * 认证服务启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并监听 9081 端口
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
