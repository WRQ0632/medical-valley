package com.medicalvalley.server.service;

import com.medicalvalley.server.modules.settlement.SettlementApplyRequest;

/** 企业端所有正式申请提交共用的校验；保存草稿时不要求字段完整。 */
final class SettlementApplyValidation {
    private SettlementApplyValidation() {}

    static SettlementApplyRequest forSubmission(SettlementApplyRequest request) {
        if (request == null) throw new IllegalArgumentException("申请信息不能为空");
        String name = text(request.enterpriseName(), 128, "企业名称", true);
        String contact = text(request.contactName(), 32, "联系人", true);
        String phone = text(request.contactPhone(), 20, "联系电话", true);
        if (!phone.matches("1[0-9]{10}")) throw new IllegalArgumentException("联系电话格式不正确");
        return new SettlementApplyRequest(name, contact, phone,
            text(request.industry(), 64, "所属行业", false),
            text(request.scale(), 32, "企业规模", false),
            text(request.address(), 255, "企业地址", false),
            text(request.description(), 500, "企业简介", false));
    }

    private static String text(String value, int maximum, String label, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) throw new IllegalArgumentException(label + "不能为空");
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maximum) throw new IllegalArgumentException(label + "不能超过 " + maximum + " 字符");
        return normalized;
    }
}
