package com.eduagent.micro.knowledge;

import com.eduagent.api.HealthController;
import com.eduagent.api.web.KnowledgeController;
import com.eduagent.api.web.MemoryController;
import com.eduagent.api.web.ToolController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * 能力服务：知识库、MCP 工具与用户记忆。
 *
 * <p>职责：微服务版中独立承载 /api/v1/knowledge、/api/v1/tools 与 /api/v1/memory，
 * 默认监听 9084 端口，由网关按前缀转发。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.kernel", "com.eduagent.datasource",
        "com.eduagent.api.config", "com.eduagent.api.security"
})
// 仅注册能力域（知识库、工具、记忆）与健康检查控制器
@Import({KnowledgeController.class, ToolController.class, MemoryController.class, HealthController.class})
public class KnowledgeServiceApplication {

    /**
     * 能力服务启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并监听 9084 端口
        SpringApplication.run(KnowledgeServiceApplication.class, args);
    }
}
