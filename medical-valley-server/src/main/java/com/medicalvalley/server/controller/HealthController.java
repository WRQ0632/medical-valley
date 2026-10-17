package com.medicalvalley.server.controller;

import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.service.KnowledgeService;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final ParkQueryMapper parkQueryMapper;
    private final AiProperties aiProperties;
    private final KnowledgeService knowledgeService;

    public HealthController(ParkQueryMapper parkQueryMapper, AiProperties aiProperties, KnowledgeService knowledgeService) {
        this.parkQueryMapper = parkQueryMapper;
        this.aiProperties = aiProperties;
        this.knowledgeService = knowledgeService;
    }

    /**
     * 健康检查接口
     * 聚合数据库连通性、AI 开关状态与知识库索引状态，供交付现场排障。
     * 该接口公开访问（AuthInterceptor 排除清单内），只返回只读探活信息，不暴露连接串、账号等敏感数据。
     * 任一组件检查失败时整体标记为 degraded 并正常返回，不抛 500。
     *
     * @return ApiResponse 包含健康状态信息：status（up 正常 / degraded 降级）、db（up 可用 / down 不可用）、
     *         ai（enabled 已启用 / mock 演示模式 / disabled 未启用）、knowledgeIndex（知识库索引状态和说明）
     */
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        boolean degraded = false;

        String db = checkDb();
        data.put("db", db);
        degraded |= "down".equals(db);

        data.put("ai", aiStatus());

        Map<String, String> knowledgeIndex = knowledgeIndexStatus();
        data.put("knowledgeIndex", knowledgeIndex);
        degraded |= knowledgeIndex == null || "failed".equals(knowledgeIndex.get("state"));

        data.put("status", degraded ? "degraded" : "up");
        return ApiResponse.success(data);
    }

    /**
     * 数据库连通性检查：执行轻量 SELECT 1，失败时记日志并标记 down（不抛出）。
     * @return 数据库状态：up 表示可用，down 表示不可用
     */
    private String checkDb() {
        try {
            parkQueryMapper.ping();
            return "up";
        } catch (Exception e) {
            log.warn("健康检查：数据库连通性检查失败", e);
            return "down";
        }
    }

    /**
     * AI 功能状态：enabled 表示已启用真实模型链路，mock 表示演示模式，disabled 表示未启用。
     * @return AI 状态：enabled 表示已启用，mock 表示演示模式，disabled 表示未启用
     */
    private String aiStatus() {
        if (!aiProperties.isEnabled()) {
            return "disabled";
        }
        return aiProperties.isMock() ? "mock" : "enabled";
    }

    /**
     * 知识库索引状态（state/message），读取失败时记日志并返回 null（整体降级为 degraded）。
     * @return 包含 state/message 的 Map；读取失败返回 null
     */
    private Map<String, String> knowledgeIndexStatus() {
        try {
            KnowledgeService.IndexStatus status = knowledgeService.status();
            Map<String, String> result = new LinkedHashMap<>();
            result.put("state", status.state());
            result.put("message", status.message());
            return result;
        } catch (Exception e) {
            log.warn("健康检查：知识库索引状态读取失败", e);
            return null;
        }
    }
}
