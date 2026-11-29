package com.eduagent.micro.system;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 系统域微服务启动类（端口 9081）。
 *
 * <p>只扫描框架层、本域全部五层组件，以及本启动包；
 * Mapper 显式限定为本域 dal.mapper，避免与框架全局扫描产生歧义。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.framework",
        "com.eduagent.module.system",
        "com.eduagent.micro.system"
})
@MapperScan("com.eduagent.module.system.dal.mapper")
public class SystemServerApplication {

    /**
     * 启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 指定本域独立配置文件，避免与单体入口 application.yml 及其他微服务配置冲突
        System.setProperty("spring.config.name", "application-system");
        SpringApplication.run(SystemServerApplication.class, args);
    }
}
