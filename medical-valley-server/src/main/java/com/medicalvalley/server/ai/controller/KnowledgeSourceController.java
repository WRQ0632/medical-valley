package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.service.KnowledgeService;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.UserContext;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/ai/knowledge/sources", "/api/settlement/ai/knowledge/sources"})
public class KnowledgeSourceController {
    private final KnowledgeService service;
    public KnowledgeSourceController(KnowledgeService service) { this.service = service; }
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
