package com.medicalvalley.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MedicalValleyServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(MedicalValleyServerApplication.class, args);
    }
}
