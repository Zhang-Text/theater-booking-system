package com.theater;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 剧院票务管理系统 —— 启动类
 *
 * @EnableScheduling 开启定时任务，用于扫描超时未支付订单并自动释放座位
 */
@SpringBootApplication
@MapperScan("com.theater.mapper")
@EnableScheduling
public class TheaterApplication {

    public static void main(String[] args) {
        SpringApplication.run(TheaterApplication.class, args);
        System.out.println("\n==============================================");
        System.out.println("  剧院票务管理系统 后端启动成功");
        System.out.println("  接口地址: http://localhost:8080/api");
        System.out.println("==============================================\n");
    }
}
