package com.eduagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * EduAgent Platform 单体启动入口。
 *
 * <p>业务模块的 {@code -server} 同时包含微服务启动类（{@code com.eduagent.micro.*}），
 * 因此单体入口显式枚举扫描包，避免误加载各微服务启动类；框架层与全部业务模块仍完整装配。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.common",
        "com.eduagent.framework",
        "com.eduagent.module.system",
        "com.eduagent.module.agent",
        "com.eduagent.module.knowledge",
        "com.eduagent.module.chat",
        "com.eduagent.module.govern",
        "com.eduagent.module.teaching"
})
@EnableFeignClients(basePackages = "com.eduagent")
public class EduAgentApplication {

    /**
     * 应用主入口，启动 Spring Boot 容器。
     *
     * @param args 命令行启动参数
     */
    public static void main(String[] args) {
        // 启动 Spring 应用上下文并加载全部组件
        SpringApplication.run(EduAgentApplication.class, args);
    }
}
