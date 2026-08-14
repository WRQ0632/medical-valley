package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.SettlementPasswordUpdateRequest;
import com.medicalvalley.server.modules.settlement.SettlementProfileItem;
import com.medicalvalley.server.modules.settlement.SettlementProfileUpdateRequest;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 入驻平台企业资料控制器
 * 处理入驻企业的资料查询、资料更新和修改密码
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/profile")
public class SettlementProfileController {

    private final SettlementService settlementService;

    public SettlementProfileController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取企业资料
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @return ApiResponse 包含企业资料
     */
    @GetMapping
    public ApiResponse<SettlementProfileItem> get(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        return ApiResponse.success(settlementService.getProfile(actualToken));
    }

    /**
     * 更新企业联系资料
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param request 资料更新请求，包含联系人、联系电话
     * @return ApiResponse 包含更新后的企业资料
     */
    @PutMapping
    public ApiResponse<SettlementProfileItem> update(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementProfileUpdateRequest request) {
        String actualToken = token.replace("Bearer ", "");
        return ApiResponse.success("保存成功", settlementService.updateProfile(actualToken, request));
    }

    /**
     * 修改登录密码
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param request 修改密码请求，包含原密码和新密码
     * @return ApiResponse 操作结果
     */
    @PutMapping("/password")
    public ApiResponse<Void> changePassword(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementPasswordUpdateRequest request) {
        String actualToken = token.replace("Bearer ", "");
        settlementService.changePassword(actualToken, request);
        return ApiResponse.success("密码修改成功", null);
    }
}
