package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.modules.AiConversationEntry;
import com.medicalvalley.server.ai.modules.AiConversationSummary;
import com.medicalvalley.server.ai.service.AiConversationService;
import com.medicalvalley.server.common.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 企业端助手历史会话；不暴露管理端会话或其他企业账号记录。 */
@RestController
@RequestMapping("/api/settlement/ai/conversations")
public class SettlementAiConversationController {
    private final AiConversationService service;

    public SettlementAiConversationController(AiConversationService service) {
        this.service = service;
    }

    /** 将当前企业账号的办理任务关联到其助手会话事件。 */
    public record ApplyTaskLinkRequest(String taskId) {}
    /** 恢复助手报修卡片所需的工单状态。 */
    public record RepairStateRequest(String status, String repairNo) {}

    private String token(String authorization) {
        return authorization == null ? "" : authorization.replace("Bearer ", "").trim();
    }

    /** 列出当前企业账号的会话摘要。
     * @param authorization 当前企业用户会话令牌
     * @return 当前账号最近会话
     */
    @GetMapping
    public ApiResponse<List<AiConversationSummary>> list(@RequestHeader("Authorization") String authorization) {
        return ApiResponse.success(service.list(token(authorization)));
    }

    /** 读取本人会话中的消息和卡片事件。
     * @param authorization 当前企业用户会话令牌
     * @param sessionId 会话 ID
     * @return 会话记录
     */
    @GetMapping("/{sessionId}")
    public ApiResponse<List<AiConversationEntry>> entries(@RequestHeader("Authorization") String authorization,
            @PathVariable String sessionId) {
        return ApiResponse.success(service.entries(token(authorization), sessionId));
    }

    /** 将本人会话中的入驻卡片关联到已保存的办理任务。
     * @param authorization 当前企业用户会话令牌
     * @param sessionId 会话 ID
     * @param eventId 卡片事件 ID
     * @param request 办理任务 ID
     * @return 空响应
     */
    @PatchMapping("/{sessionId}/events/{eventId}/apply-task")
    public ApiResponse<Void> linkApplyTask(@RequestHeader("Authorization") String authorization,
            @PathVariable String sessionId, @PathVariable String eventId,
            @RequestBody ApplyTaskLinkRequest request) {
        service.linkApplyTask(token(authorization), sessionId, eventId, request.taskId());
        return ApiResponse.success("已关联办理任务", null);
    }

    /** 更新本人会话中报修卡片的最终展示状态。
     * @param authorization 当前企业用户会话令牌
     * @param sessionId 会话 ID
     * @param eventId 卡片事件 ID
     * @param request 工单状态和编号
     * @return 空响应
     */
    @PatchMapping("/{sessionId}/events/{eventId}/repair")
    public ApiResponse<Void> updateRepair(@RequestHeader("Authorization") String authorization,
            @PathVariable String sessionId, @PathVariable String eventId,
            @RequestBody RepairStateRequest request) {
        service.updateRepairEvent(token(authorization), sessionId, eventId, request.status(), request.repairNo());
        return ApiResponse.success("已保存报修卡片状态", null);
    }
}
