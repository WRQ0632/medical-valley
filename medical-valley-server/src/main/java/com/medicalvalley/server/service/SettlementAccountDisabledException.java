package com.medicalvalley.server.service;

/** 企业账号被禁用时用于区分普通权限拒绝的认证异常。 */
public class SettlementAccountDisabledException extends SecurityException {
    public static final String CODE = "SETTLEMENT_ACCOUNT_DISABLED";

    public SettlementAccountDisabledException() {
        super("账号已被禁用，请重新登录");
    }
}
