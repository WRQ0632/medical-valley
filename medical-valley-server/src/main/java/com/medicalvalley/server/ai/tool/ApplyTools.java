package com.medicalvalley.server.ai.tool;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 对话式入驻申请起草工具。
 * 只起草、不写库：把模型从用户描述中提取的入驻信息整理成与
 * POST /api/settlement/apply/submit 请求体对齐的 payload，存入 holder
 * 并通过回调向 SSE 流发射 confirm 事件；最终提交由用户在前端确认后调现有接口完成。
 */
public class ApplyTools {

    /** 入驻申请行业选项（与企业端表单一致） */
    private static final List<String> INDUSTRIES = List.of(
        "生物医药", "医疗器械", "医疗信息化", "健康管理", "医学检验", "医药研发", "医疗设备", "其他"
    );

    /** 入驻申请规模选项（与企业端表单一致） */
    private static final List<String> SCALES = List.of(
        "50人以下", "50-200人", "200-500人", "500人以上"
    );

    private final ApplyDraftHolder holder;
    /** 草稿就绪回调（由 AiChatService 注入，负责向 SSE 流发射 confirm 事件） */
    private final Consumer<Map<String, Object>> confirmCallback;

    public ApplyTools(ApplyDraftHolder holder, Consumer<Map<String, Object>> confirmCallback) {
        this.holder = holder;
        this.confirmCallback = confirmCallback;
    }

    /**
     * 生成待确认入驻申请表单。
     * 必填字段缺失时不生成表单，返回提示让模型向用户追问；
     * 行业/规模无法映射时提示用户在既定选项中选择。
     * @param enterpriseName 企业名称
     * @param contactName 联系人姓名
     * @param contactPhone 联系电话
     * @param industry 所属行业，可选
     * @param scale 员工人数规模，可选
     * @param address 园区地址，可选
     * @param description 申请说明，可选
     * @return 给模型的结果文本
     */
    @Tool("根据用户提供的入驻信息生成待确认的入驻申请表单（只起草，不会提交）。" +
        "参数为从用户描述中提取的企业名称、联系人、联系电话及可选的所属行业、员工人数、园区地址、申请说明。")
    public String prepareApplyDraft(
        @P("企业名称") String enterpriseName,
        @P("联系人姓名") String contactName,
        @P("联系电话") String contactPhone,
        @P("所属行业，可选：生物医药、医疗器械、医疗信息化、健康管理、医学检验、医药研发、医疗设备、其他；用户没提则为空") String industry,
        @P("员工人数规模，可选：50人以下、50-200人、200-500人、500人以上；用户没提则为空") String scale,
        @P("园区地址，如「A栋301」，用户没提则为空") String address,
        @P("申请说明，用户没提则为空") String description) {

        List<String> missing = new ArrayList<>();
        if (isBlank(enterpriseName)) {
            missing.add("企业名称");
        }
        if (isBlank(contactName)) {
            missing.add("联系人");
        }
        if (isBlank(contactPhone)) {
            missing.add("联系电话");
        }
        if (!missing.isEmpty()) {
            return "信息不全，缺少：" + String.join("、", missing)
                + "。请向用户追问补齐后再调用本工具生成表单。";
        }

        if (!isBlank(industry) && !INDUSTRIES.contains(industry.trim())) {
            return "入驻申请行业「" + industry.trim() + "」无法识别，必须在以下八类中选择："
                + String.join("、", INDUSTRIES) + "。请与用户确认所属行业后重试。";
        }
        if (!isBlank(scale) && !SCALES.contains(scale.trim())) {
            return "员工人数规模「" + scale.trim() + "」无法识别，必须在以下四档中选择："
                + String.join("、", SCALES) + "。请与用户确认规模后重试。";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("enterpriseName", enterpriseName.trim());
        payload.put("contactName", contactName.trim());
        payload.put("contactPhone", contactPhone.trim());
        if (!isBlank(industry)) {
            payload.put("industry", industry.trim());
        }
        if (!isBlank(scale)) {
            payload.put("scale", scale.trim());
        }
        if (!isBlank(address)) {
            payload.put("address", address.trim());
        }
        if (!isBlank(description)) {
            payload.put("description", description.trim());
        }

        holder.set(payload);
        confirmCallback.accept(payload);
        return "已生成待确认入驻申请表单并推送用户确认。"
            + "请回复用户：已生成入驻申请表单，请核对信息并确认后提交。";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
