package com.eduagent.micro.knowledge;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 知识库域微服务启动类（端口 9084）。
 *
 * <p>扫描框架层、本域全部五层组件，以及系统域的非 Controller 子包（登录用户与令牌认证）。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.framework",
        "com.eduagent.module.knowledge",
        "com.eduagent.micro.knowledge",
        "com.eduagent.module.system.service",
        "com.eduagent.module.system.manager",
        "com.eduagent.module.system.dal",
        "com.eduagent.module.system.enums",
        "com.eduagent.module.system.convert",
        "com.eduagent.module.system.config"
})
@MapperScan({
        "com.eduagent.module.knowledge.dal.mapper",
        "com.eduagent.module.system.dal.mapper"
})
public class KnowledgeServerApplication {

    /**
     * 启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 指定本域独立配置文件，避免与单体入口 application.yml 及其他微服务配置冲突
        System.setProperty("spring.config.name", "application-knowledge");
        SpringApplication.run(KnowledgeServerApplication.class, args);
    }
}
