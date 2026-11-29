package com.eduagent.micro.govern;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 治理域微服务启动类（端口 9085）。
 *
 * <p>扫描框架层、本域全部五层组件，以及 system / chat / agent / knowledge / teaching 的
 * 非 Controller 子包；开启 Feign 客户端扫描，用于调用 chat 服务的内部链路接口。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.framework",
        "com.eduagent.module.govern",
        "com.eduagent.micro.govern",
        "com.eduagent.module.system.service",
        "com.eduagent.module.system.manager",
        "com.eduagent.module.system.dal",
        "com.eduagent.module.system.enums",
        "com.eduagent.module.system.convert",
        "com.eduagent.module.system.config",
        "com.eduagent.module.chat.service",
        "com.eduagent.module.chat.manager",
        "com.eduagent.module.chat.dal",
        "com.eduagent.module.chat.enums",
        "com.eduagent.module.chat.convert",
        "com.eduagent.module.chat.config",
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
        "com.eduagent.module.knowledge.config",
        "com.eduagent.module.teaching.service",
        "com.eduagent.module.teaching.manager",
        "com.eduagent.module.teaching.dal",
        "com.eduagent.module.teaching.enums",
        "com.eduagent.module.teaching.convert",
        "com.eduagent.module.teaching.config"
})
@MapperScan({
        "com.eduagent.module.govern.dal.mapper",
        "com.eduagent.module.system.dal.mapper",
        "com.eduagent.module.chat.dal.mapper",
        "com.eduagent.module.agent.dal.mapper",
        "com.eduagent.module.knowledge.dal.mapper",
        "com.eduagent.module.teaching.dal.mapper"
})
@EnableFeignClients(basePackages = "com.eduagent.module.chat.api")
public class GovernServerApplication {

    /**
     * 启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 指定本域独立配置文件，避免与单体入口 application.yml 及其他微服务配置冲突
        System.setProperty("spring.config.name", "application-govern");
        SpringApplication.run(GovernServerApplication.class, args);
    }
}
