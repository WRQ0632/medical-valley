package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.service.KnowledgeService;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.UserContext;
import org.springframework.web.bind.annotation.*;

/**
 * 双端知识来源预览接口，按当前认证身份应用对应的可见范围。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping({"/api/ai/knowledge/sources", "/api/settlement/ai/knowledge/sources"})
public class KnowledgeSourceController {
    private final KnowledgeService service;
    public KnowledgeSourceController(KnowledgeService service) { this.service = service; }

    /**
     * 预览聊天引用的公告或知识文档；企业端只能读取公开来源。
     *
     * @param kind 来源类型
     * @param id 来源 ID
     * @return 来源标题、正文和位置
     */
    @GetMapping("/{kind}/{id}")
    public ApiResponse<KnowledgeService.SourcePreview> preview(@PathVariable String kind, @PathVariable String id) {
        Object user = UserContext.getCurrentUser();
        String scope;
        if (user instanceof AuthUser) scope = "park";
        else if (user instanceof SettlementAuthUser) scope = "settlement";
        else throw new SecurityException("请先登录");
        return ApiResponse.success(service.source(kind, id, scope));
    }
}
