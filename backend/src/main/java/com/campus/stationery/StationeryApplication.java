package com.campus.stationery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// AI辅助初稿：禁止自动生成演示管理员；正式认证在auth模块实现。
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class StationeryApplication {
    public static void main(String[] args) {
        SpringApplication.run(StationeryApplication.class, args);
    }
}
