package com.campus.stationery.config;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

// AI辅助初稿：扫描配置独立于启动类，JSON/Web切片测试不加载数据库Mapper。
@Configuration
@MapperScan(basePackages = "com.campus.stationery", annotationClass = Mapper.class)
public class MyBatisConfig {}
