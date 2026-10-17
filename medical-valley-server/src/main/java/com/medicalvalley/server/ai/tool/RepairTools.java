package com.medicalvalley.server.ai.tool;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 对话式报修起草工具。
 * 只起草、不写库：把模型从用户描述中提取的报修信息整理成与
 * POST /api/settlement/repairs/submit 请求体对齐的 payload，存入 holder
 * 并通过回调向 SSE 流发射 confirm 事件；最终提交由用户在前端确认后调现有接口完成。
 */
public class RepairTools {

    /** 字典 repair_type 的合法 code（water/ac/fire/access） */
    private static final Map<String, String> TYPE_LABELS = Map.of(
        "water", "水管维修",
        "ac", "空调维修",
        "fire", "消防维修",
        "access", "门禁维修"
    );

    private final RepairDraftHolder holder;
    /** 草稿就绪回调（由 AiChatService 注入，负责向 SSE 流发射 confirm 事件） */
    private final Consumer<Map<String, Object>> confirmCallback;

    public RepairTools(RepairDraftHolder holder, Consumer<Map<String, Object>> confirmCallback) {
        this.holder = holder;
        this.confirmCallback = confirmCallback;
    }

    /**
     * 生成待确认报修表单。
     * 字段缺失时不生成表单，返回提示让模型向用户追问；类型无法映射时提示用户在四类中选择。
     * @param repairType 报修类别代码或用户描述
     * @param content 故障内容
     * @param location 故障位置，可选
     * @param reporter 联系人姓名
     * @param phone 联系电话
     * @return 给模型的结果文本
     */
    @Tool("根据用户描述的报修诉求生成待确认的报修表单（只起草，不会提交）。" +
        "参数为从用户描述中提取的报修类型、故障内容、位置、联系人、电话。")
    public String prepareRepairDraft(
        @P("报修类型，code 为 water=水管、ac=空调、fire=消防、access=门禁；也可能传入中文描述") String repairType,
        @P("故障内容描述") String content,
        @P("故障位置，如「三楼」「A栋502」，用户没提则为空") String location,
        @P("联系人姓名") String reporter,
        @P("联系电话") String phone) {

        List<String> missing = new ArrayList<>();
        if (isBlank(repairType)) {
            missing.add("报修类型");
        }
        if (isBlank(content)) {
            missing.add("故障内容");
        }
        if (isBlank(reporter)) {
            missing.add("联系人");
        }
        if (isBlank(phone)) {
            missing.add("联系电话");
        }
        if (!missing.isEmpty()) {
            return "信息不全，缺少：" + String.join("、", missing)
                + "。请向用户追问补齐这些信息后，再调用本工具生成表单。";
        }

        String typeCode = mapRepairType(repairType);
        if (typeCode == null) {
            return "暂不支持「" + repairType.trim() + "」类型的报修，目前仅支持：水管维修、空调维修、消防维修、门禁维修。"
                + "请与用户确认故障属于哪一类后重试。";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("repairType", typeCode);
        payload.put("content", isBlank(location) ? content.trim() : location.trim() + "：" + content.trim());
        if (!isBlank(location)) {
            payload.put("location", location.trim()); // 展示用附加字段，submit 接口不消费
        }
        payload.put("reporter", reporter.trim());
        payload.put("phone", phone.trim());

        holder.set(payload);
        confirmCallback.accept(payload);
        return "已生成待确认报修表单（类型：" + TYPE_LABELS.get(typeCode) + "）并推送用户确认。"
            + "请回复用户：已生成报修表单，请核对信息并确认后提交。";
    }

    /**
     * 把模型给出的类型描述映射到字典 repair_type 的 code。
     * 已是合法 code 直接返回；中文描述按关键词归一；无法识别返回 null。
     */
    private static String mapRepairType(String input) {
        String value = input.trim().toLowerCase();
        if (TYPE_LABELS.containsKey(value)) {
            return value;
        }
        if (value.contains("空调") || value.contains("制冷") || value.contains("暖气")) {
            return "ac";
        }
        if (value.contains("水") || value.contains("漏")) {
            return "water";
        }
        if (value.contains("消防") || value.contains("灭火")) {
            return "fire";
        }
        if (value.contains("门禁") || value.contains("门锁")) {
            return "access";
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
