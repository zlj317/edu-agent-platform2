package com.eduagent.micro.teaching;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 教学域微服务启动类（端口 9086）。
 *
 * <p>扫描框架层、本域全部五层组件，以及系统域的非 Controller 子包（登录用户与令牌认证）。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.framework",
        "com.eduagent.module.teaching",
        "com.eduagent.micro.teaching",
        "com.eduagent.module.system.service",
        "com.eduagent.module.system.manager",
        "com.eduagent.module.system.dal",
        "com.eduagent.module.system.enums",
        "com.eduagent.module.system.convert",
        "com.eduagent.module.system.config"
})
@MapperScan({
        "com.eduagent.module.teaching.dal.mapper",
        "com.eduagent.module.system.dal.mapper"
})
public class TeachingServerApplication {

    /**
     * 启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 指定本域独立配置文件，避免与单体入口 application.yml 及其他微服务配置冲突
        System.setProperty("spring.config.name", "application-teaching");
        SpringApplication.run(TeachingServerApplication.class, args);
    }
}
