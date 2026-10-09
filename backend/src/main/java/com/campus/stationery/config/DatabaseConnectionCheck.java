package com.campus.stationery.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// AI辅助初稿：启动时真实连接数据库，避免Web服务启动却根本连不上数据库。
@Component
public class DatabaseConnectionCheck implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DatabaseConnectionCheck.class);
    private final JdbcTemplate jdbc;
    public DatabaseConnectionCheck(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override public void run(ApplicationArguments args) {
        Integer ready = jdbc.queryForObject("SELECT 1", Integer.class);
        if (!Integer.valueOf(1).equals(ready)) throw new IllegalStateException("数据库连接验证失败");
        log.info("数据库连接验证成功");
    }
}
