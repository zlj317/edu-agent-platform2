package com.eduagent.micro.chat;

import com.eduagent.api.HealthController;
import com.eduagent.api.web.ChatController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * 会话服务：SSE 流式对话、引用溯源与反馈。
 *
 * <p>职责：微服务版中独立承载 /api/v1/chat、/api/v1/conversations 与 /api/v1/messages，
 * 默认监听 9083 端口；其中 /api/v1/chat/stream 由网关做流式透传。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.kernel", "com.eduagent.datasource",
        "com.eduagent.api.config", "com.eduagent.api.security"
})
// 仅注册会话域与健康检查控制器，保证流式接口独占该进程的虚拟线程资源
@Import({ChatController.class, HealthController.class})
public class ChatServiceApplication {

    /**
     * 会话服务启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并监听 9083 端口
        SpringApplication.run(ChatServiceApplication.class, args);
    }
}
