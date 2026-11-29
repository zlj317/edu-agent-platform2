package com.eduagent.micro.catalog;

import com.eduagent.api.HealthController;
import com.eduagent.api.web.AgentController;
import com.eduagent.api.web.PromptController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * 资产服务：Agent Profile 与 Prompt 版本管理。
 *
 * <p>职责：微服务版中独立承载 /api/v1/agents 与 /api/v1/prompts，
 * 默认监听 9082 端口，由网关按前缀转发。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.kernel", "com.eduagent.datasource",
        "com.eduagent.api.config", "com.eduagent.api.security"
})
// 仅注册资产域（Agent、Prompt）与健康检查控制器
@Import({AgentController.class, PromptController.class, HealthController.class})
public class CatalogServiceApplication {

    /**
     * 资产服务启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并监听 9082 端口
        SpringApplication.run(CatalogServiceApplication.class, args);
    }
}
