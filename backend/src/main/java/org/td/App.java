package org.td;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 链枢·制造业供应链智能协同平台 启动类。
 * 单实例运行：MQ 只做即时通知，所有"定时判断"由 @Scheduled 扫表完成。
 */
@EnableRabbit
@EnableScheduling
@SpringBootApplication
@MapperScan("org.td.*.mapper")
public class App {

    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }
}
