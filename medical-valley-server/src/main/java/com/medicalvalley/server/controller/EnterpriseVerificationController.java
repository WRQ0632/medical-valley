package com.medicalvalley.server.controller;

import com.medicalvalley.server.security.NewPassword;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.mapper.EnterpriseVerificationMapper;
import com.medicalvalley.server.service.EnterpriseVerificationService;
import com.medicalvalley.server.service.EnterpriseAccountPasswordService;
import com.medicalvalley.server.security.RequirePermission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

/**
 * 提供管理员核验企业账号归属、撤销核验、重置密码和查询审计记录的接口。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping("/api/enterprise-accounts")
public class EnterpriseVerificationController {
    private final EnterpriseVerificationService service;
    private final EnterpriseAccountPasswordService passwordService;
    public EnterpriseVerificationController(EnterpriseVerificationService service, EnterpriseAccountPasswordService passwordService) {
        this.service=service; this.passwordService=passwordService;
    }
    /** 管理员确认企业归属时提交的目标企业、版本和核验依据。
     * @param enterpriseId 绑定目标企业 ID
     * @param expectedRevision 页面读取的账号核验版本
     * @param evidence 核验依据
     */
    public record VerifyRequest(@NotNull @Positive Long enterpriseId,@NotNull @Min(0) Long expectedRevision,@NotBlank @Size(max=1000) String evidence) {}
    /** 管理员撤销企业归属核验时提交的版本和操作依据。
     * @param expectedRevision 页面读取的账号核验版本
     * @param evidence 撤销依据
     */
    public record RevokeRequest(@NotNull @Min(0) Long expectedRevision,@NotBlank @Size(max=1000) String evidence) {}
    /** 管理员为企业账号设置的新密码。
     * @param newPassword 新密码
     */
    public record PasswordResetRequest(@NotBlank @NewPassword String newPassword) {}

    /** 分页查询企业账号及其当前核验状态，需要申请查看权限。
     * @param keyword 账号或企业名称关键词
     * @param verified 核验状态筛选
     * @param page 页码
     * @param pageSize 每页条数
     * @return 企业账号分页结果
     */
    @GetMapping @RequirePermission("apply:view")
    public ApiResponse<com.medicalvalley.server.common.PageResponse<EnterpriseVerificationMapper.Account>> list(
        @RequestParam(defaultValue="") String keyword,@RequestParam(required=false) Boolean verified,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) { return ApiResponse.success(service.list(keyword,verified,page,pageSize)); }
    /** 按关键词查询可绑定的有效企业，需要申请更新权限。
     * @param keyword 企业名称关键词或企业 ID
     * @return 可绑定企业列表
     */
    @GetMapping("/targets") @RequirePermission("apply:update")
    public ApiResponse<java.util.List<EnterpriseVerificationMapper.Target>> targets(@RequestParam(defaultValue="") String keyword) { return ApiResponse.success(service.targets(keyword)); }
    /** 核验账号归属并记录管理员提供的依据，需要申请更新权限。
     * @param id 企业用户 ID
     * @param request 目标企业、当前版本和核验依据
     * @return 空响应
     */
    @PostMapping("/{id}/verify") @RequirePermission("apply:update")
    public ApiResponse<Void> verify(@PathVariable long id,@Valid @RequestBody VerifyRequest request) { service.verify(id,request.enterpriseId(),request.expectedRevision(),request.evidence()); return ApiResponse.success("企业归属核验完成",null); }
    /** 撤销账号核验并记录操作依据，需要申请更新权限。
     * @param id 企业用户 ID
     * @param request 当前版本和撤销依据
     * @return 空响应
     */
    @PostMapping("/{id}/revoke") @RequirePermission("apply:update")
    public ApiResponse<Void> revoke(@PathVariable long id,@Valid @RequestBody RevokeRequest request) { service.revoke(id,request.expectedRevision(),request.evidence()); return ApiResponse.success("已撤销企业核验",null); }
    /** 重置企业账号密码并撤销原有登录会话，需要申请更新权限。
     * @param id 企业用户 ID
     * @param request 新密码
     * @return 空响应
     */
    @PostMapping("/{id}/password") @RequirePermission("apply:update")
    public ApiResponse<Void> resetPassword(@PathVariable long id,@Valid @RequestBody PasswordResetRequest request) {
        passwordService.updateEnterpriseAccountPassword(id,request.newPassword());
        return ApiResponse.success("企业账号密码已重置，原登录会话已撤销",null);
    }
    /** 分页查询指定账号的核验审计记录，需要申请查看权限。
     * @param id 企业用户 ID
     * @param page 页码
     * @param pageSize 每页条数
     * @return 核验审计分页结果
     */
    @GetMapping("/{id}/audits") @RequirePermission("apply:view")
    public ApiResponse<com.medicalvalley.server.common.PageResponse<EnterpriseVerificationMapper.Audit>> audits(@PathVariable long id,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) { return ApiResponse.success(service.audits(id,page,pageSize)); }
}
