package com.eduagent.micro.chat;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 会话域微服务启动类（端口 9083）。
 *
 * <p>扫描框架层、本域全部五层组件，以及 system / agent / knowledge 的非 Controller 子包；
 * 跨域只装配 service / manager / dal / enums / convert / config，避免其它域接口被重复注册。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.framework",
        "com.eduagent.module.chat",
        "com.eduagent.micro.chat",
        "com.eduagent.module.system.service",
        "com.eduagent.module.system.manager",
        "com.eduagent.module.system.dal",
        "com.eduagent.module.system.enums",
        "com.eduagent.module.system.convert",
        "com.eduagent.module.system.config",
        "com.eduagent.module.agent.service",
        "com.eduagent.module.agent.manager",
        "com.eduagent.module.agent.dal",
        "com.eduagent.module.agent.enums",
        "com.eduagent.module.agent.convert",
        "com.eduagent.module.agent.config",
        "com.eduagent.module.knowledge.service",
        "com.eduagent.module.knowledge.manager",
        "com.eduagent.module.knowledge.dal",
        "com.eduagent.module.knowledge.enums",
        "com.eduagent.module.knowledge.convert",
        "com.eduagent.module.knowledge.config"
})
@MapperScan({
        "com.eduagent.module.chat.dal.mapper",
        "com.eduagent.module.system.dal.mapper",
        "com.eduagent.module.agent.dal.mapper",
        "com.eduagent.module.knowledge.dal.mapper"
})
public class ChatServerApplication {

    /**
     * 启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 指定本域独立配置文件，避免与单体入口 application.yml 及其他微服务配置冲突
        System.setProperty("spring.config.name", "application-chat");
        SpringApplication.run(ChatServerApplication.class, args);
    }
}
