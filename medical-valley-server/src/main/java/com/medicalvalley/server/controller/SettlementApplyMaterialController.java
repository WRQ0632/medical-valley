package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.ApplyMaterialItem;
import com.medicalvalley.server.service.ApplyMaterialService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 结算平台申请材料控制器
 * 处理入驻申请补充材料的上传、列表与下载（认证复用 /api/settlement 既有会话校验）
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/apply")
public class SettlementApplyMaterialController {

    private final ApplyMaterialService applyMaterialService;

    public SettlementApplyMaterialController(ApplyMaterialService applyMaterialService) {
        this.applyMaterialService = applyMaterialService;
    }

    /**
     * 上传申请材料
     * 申请处于待审核/处理中时，由归属账号上传补充材料（仅支持 PDF/JPG/PNG，不超过 5 MB）
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param applyId 申请ID
     * @param file 材料文件
     * @return ApiResponse 包含材料元数据
     */
    @PostMapping(value = "/{applyId}/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ApplyMaterialItem> upload(
            @RequestHeader("Authorization") String token,
            @PathVariable long applyId,
            @RequestPart("file") MultipartFile file) throws IOException {
        String actualToken = token.replace("Bearer ", "");
        return ApiResponse.success("材料已上传", applyMaterialService.upload(actualToken, applyId, file));
    }

    /**
     * 获取申请材料列表
     * 查询当前用户可见申请的补充材料元数据
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param applyId 申请ID
     * @return ApiResponse 包含材料元数据列表
     */
    @GetMapping("/{applyId}/materials")
    public ApiResponse<List<ApplyMaterialItem>> list(
            @RequestHeader("Authorization") String token,
            @PathVariable long applyId) {
        String actualToken = token.replace("Bearer ", "");
        return ApiResponse.success(applyMaterialService.list(actualToken, applyId));
    }

    /**
     * 下载申请材料
     * 下载当前用户可见申请的材料原件
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param applyId 申请ID
     * @param materialId 材料ID
     * @return 材料二进制内容
     */
    @GetMapping("/{applyId}/materials/{materialId}/download")
    public ResponseEntity<byte[]> download(
            @RequestHeader("Authorization") String token,
            @PathVariable long applyId,
            @PathVariable long materialId) {
        String actualToken = token.replace("Bearer ", "");
        var material = applyMaterialService.download(actualToken, applyId, materialId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(material.meta().fileName(), StandardCharsets.UTF_8).build().toString())
            .body(material.content());
    }
}
