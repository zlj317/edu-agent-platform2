package com.eduagent.framework.mybatis;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 全局配置。
 *
 * <p>职责：扫描各业务模块的 Mapper 接口，并注册分页插件。
 * 分页方言通过配置项 {@code eduagent.mybatis.db-type} 指定（MYSQL / H2 等），
 * 以便在 MySQL 主库与 H2 演示库之间切换。</p>
 */
@Configuration
@MapperScan({
        "com.eduagent.module.system.dal.mapper",
        "com.eduagent.module.agent.dal.mapper",
        "com.eduagent.module.knowledge.dal.mapper",
        "com.eduagent.module.chat.dal.mapper",
        "com.eduagent.module.govern.dal.mapper",
        "com.eduagent.module.teaching.dal.mapper"
})
public class MybatisPlusConfig {

    /** 数据库类型配置，缺省 MYSQL；取值需与 {@link DbType} 枚举名一致。 */
    @Value("${eduagent.mybatis.db-type:MYSQL}")
    private String dbType;

    /**
     * 注册 MyBatis-Plus 插件链（当前仅包含分页插件）。
     *
     * @return MyBatis-Plus 拦截器
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 按配置的数据库方言创建分页内部拦截器，避免跨库时 LIMIT 语法不兼容
        DbType type = DbType.valueOf(dbType.toUpperCase());
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(type));
        return interceptor;
    }
}
