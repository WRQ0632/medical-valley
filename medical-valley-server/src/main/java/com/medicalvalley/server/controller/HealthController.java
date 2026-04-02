package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查控制器
 * 提供系统健康状态检查接口，用于监控服务是否正常运行
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * 健康检查接口
     * 返回系统当前运行状态
     *
     * @return ApiResponse 包含健康状态信息，status为"ok"表示服务正常
     */
    @GetMapping("/health")
    public ApiResponse<Map<String, String>> health() {
        return ApiResponse.success(Map.of("status", "ok"));
    }
}
