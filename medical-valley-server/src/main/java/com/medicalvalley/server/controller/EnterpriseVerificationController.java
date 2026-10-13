package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.mapper.EnterpriseVerificationMapper;
import com.medicalvalley.server.service.EnterpriseVerificationService;
import com.medicalvalley.server.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/enterprise-accounts")
public class EnterpriseVerificationController {
    private final EnterpriseVerificationService service;
    public EnterpriseVerificationController(EnterpriseVerificationService service) { this.service=service; }
    public record VerifyRequest(@NotNull @Positive Long enterpriseId,@NotNull @Min(0) Long expectedRevision,@NotBlank @Size(max=1000) String evidence) {}
    public record RevokeRequest(@NotNull @Min(0) Long expectedRevision,@NotBlank @Size(max=1000) String evidence) {}
    @GetMapping @RequirePermission("apply:view")
    public ApiResponse<com.medicalvalley.server.common.PageResponse<EnterpriseVerificationMapper.Account>> list(
        @RequestParam(defaultValue="") String keyword,@RequestParam(required=false) Boolean verified,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) { return ApiResponse.success(service.list(keyword,verified,page,pageSize)); }
    @GetMapping("/targets") @RequirePermission("apply:update")
    public ApiResponse<java.util.List<EnterpriseVerificationMapper.Target>> targets(@RequestParam(defaultValue="") String keyword) { return ApiResponse.success(service.targets(keyword)); }
    @PostMapping("/{id}/verify") @RequirePermission("apply:update")
    public ApiResponse<Void> verify(@PathVariable long id,@Valid @RequestBody VerifyRequest request) { service.verify(id,request.enterpriseId(),request.expectedRevision(),request.evidence()); return ApiResponse.success("企业归属核验完成",null); }
    @PostMapping("/{id}/revoke") @RequirePermission("apply:update")
    public ApiResponse<Void> revoke(@PathVariable long id,@Valid @RequestBody RevokeRequest request) { service.revoke(id,request.expectedRevision(),request.evidence()); return ApiResponse.success("已撤销企业核验",null); }
    @GetMapping("/{id}/audits") @RequirePermission("apply:view")
    public ApiResponse<com.medicalvalley.server.common.PageResponse<EnterpriseVerificationMapper.Audit>> audits(@PathVariable long id,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) { return ApiResponse.success(service.audits(id,page,pageSize)); }
}
