package com.medicalvalley.server.security;

import java.util.Locale;
import java.util.Set;

/** new-password-v1；仅校验新设置的密码，绝不能用于登录/旧密码校验或旧格式重哈希。 */
public final class NewPasswordPolicy {
    private NewPasswordPolicy() {}
    // 项目维护的小型整串清单v1（2026-10-22）：常见重复/序列/默认口令，非泄露库全集。
    // 不下载或查询真实泄露凭据；规则依据和局限见docs/05及07方案。
    private static final Set<String> COMMON = Set.of(
        "123456", "password", "123456789012345", "1234567890123456",
        "passwordpassword", "qwertyuiopasdfgh", "111111111111111", "000000000000000",
        "adminadminadmin", "medical_valley_dev", "medicalvalley123456");

    public static String require(String password, String account) {
        if (password == null || password.isBlank()) throw new IllegalArgumentException("密码不能为空");
        int count = password.codePointCount(0, password.length());
        if (count < 15 || count > 128) throw new IllegalArgumentException("新密码长度须为15～128个字符");
        if (edgeSpace(password.codePointAt(0)) || edgeSpace(password.codePointBefore(password.length()))) {
            throw new IllegalArgumentException("密码首尾不能包含空白字符");
        }
        String comparison = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(comparison) || (account != null && password.equalsIgnoreCase(account.trim()))) {
            throw new IllegalArgumentException("请勿使用常见弱口令或与账号相同的密码");
        }
        return password; // 保留原文，不trim、不规范化，不截断。
    }
    private static boolean edgeSpace(int point) {
        return point <= 0x20 || point == 0xfeff || Character.isWhitespace(point) || Character.isSpaceChar(point);
    }
}
