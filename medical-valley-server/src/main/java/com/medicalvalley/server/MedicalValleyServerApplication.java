package com.medicalvalley.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 园区管理平台后端应用入口，同时启用定时状态收敛任务。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@SpringBootApplication
@EnableScheduling
public class MedicalValleyServerApplication {

    /** 启动 Spring Boot 应用上下文。 */
    public static void main(String[] args) {
        SpringApplication.run(MedicalValleyServerApplication.class, args);
    }
}
