package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.ApplyTaskItem;
import com.medicalvalley.server.service.ApplyTaskService;
import java.io.IOException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 提供企业端入驻办理草稿、补充材料和提交操作；资源归属由会话中的企业用户确定。
 * 涉及草稿或材料变更的请求携带版本号，以拒绝过期页面的写入。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping("/api/settlement/apply/tasks")
public class SettlementApplyTaskController {
    private final ApplyTaskService service;
    public SettlementApplyTaskController(ApplyTaskService service) { this.service=service; }
    private String token(String value) { return value.replace("Bearer ",""); }
    /** 查询当前企业用户最近的办理任务。
     * @param auth 当前企业会话令牌
     * @return 最近办理任务；不存在时为空
     */
    @GetMapping("/latest")
    public ApiResponse<ApplyTaskItem> latest(@RequestHeader("Authorization") String auth) {
        return ApiResponse.success(service.latest(token(auth)));
    }
    /** 查询当前企业用户指定的办理任务。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @return 本人办理任务
     */
    @GetMapping("/{id}")
    public ApiResponse<ApplyTaskItem> get(@RequestHeader("Authorization") String auth, @PathVariable String id) {
        return ApiResponse.success(service.get(token(auth), id));
    }
    /** 创建或恢复当前企业用户的编辑中草稿。
     * @param auth 当前企业会话令牌
     * @return 当前编辑中任务
     */
    @PostMapping
    public ApiResponse<ApplyTaskItem> create(@RequestHeader("Authorization") String auth) {
        return ApiResponse.success(service.create(token(auth)));
    }
    /** 保存草稿信息；请求中的版本必须与当前任务一致。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param request 表单内容及页面读取的版本
     * @return 更新后的任务
     */
    @PutMapping("/{id}")
    public ApiResponse<ApplyTaskItem> save(@RequestHeader("Authorization") String auth,@PathVariable String id,
            @RequestBody ApplyTaskItem.SaveRequest request) {
        return ApiResponse.success(service.save(token(auth),id,request));
    }
    /** 上传办理材料并更新识别结果；请求中的版本必须与当前任务一致。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param expectedRevision 页面读取的任务版本
     * @param category 材料类别
     * @param file 上传文件
     * @return 更新后的任务
     * @throws IOException 读取上传文件失败时抛出
     */
    @PostMapping(value="/{id}/materials",consumes="multipart/form-data")
    public ApiResponse<ApplyTaskItem> upload(@RequestHeader("Authorization") String auth,@PathVariable String id,
            @RequestParam int expectedRevision,@RequestParam String category,@RequestPart("file") MultipartFile file) throws IOException {
        return ApiResponse.success(service.upload(token(auth),id,expectedRevision,category,file));
    }
    /** 删除本人仍在编辑中的草稿及其材料，并校验任务版本。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param expectedRevision 页面读取的任务版本
     * @return 空响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteDraft(@RequestHeader("Authorization") String auth, @PathVariable String id,
            @RequestParam int expectedRevision) {
        service.deleteDraft(token(auth), id, expectedRevision);
        return ApiResponse.success("草稿及附件已删除", null);
    }
    /** 删除草稿中的指定材料，并校验任务版本。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param materialId 材料 ID
     * @param expectedRevision 页面读取的任务版本
     * @return 更新后的任务
     */
    @DeleteMapping("/{id}/materials/{materialId}")
    public ApiResponse<ApplyTaskItem> remove(@RequestHeader("Authorization") String auth,@PathVariable String id,
            @PathVariable long materialId,@RequestParam int expectedRevision) {
        return ApiResponse.success(service.remove(token(auth),id,materialId,expectedRevision));
    }
    /** 下载当前企业用户任务中的指定材料。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param materialId 材料 ID
     * @return 文件下载响应
     */
    @GetMapping("/{id}/materials/{materialId}/download")
    public org.springframework.http.ResponseEntity<byte[]> download(@RequestHeader("Authorization") String auth,
            @PathVariable String id,@PathVariable long materialId) {
        var file=service.download(token(auth),id,materialId);
        return org.springframework.http.ResponseEntity.ok()
            .header("X-Content-Type-Options","nosniff")
            .header("Content-Disposition",org.springframework.http.ContentDisposition.attachment()
                .filename(file.fileName(),java.nio.charset.StandardCharsets.UTF_8).build().toString())
            .contentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM).body(file.content());
    }
    /** 核对版本和提交确认后，将草稿转为正式入驻申请。
     * @param auth 当前企业会话令牌
     * @param id 办理任务 ID
     * @param request 页面读取的版本和提交确认状态
     * @return 已提交任务
     */
    @PostMapping("/{id}/submit")
    public ApiResponse<ApplyTaskItem> submit(@RequestHeader("Authorization") String auth,@PathVariable String id,
            @RequestBody ApplyTaskItem.SubmitRequest request) {
        return ApiResponse.success(service.submit(token(auth),id,request));
    }
}
