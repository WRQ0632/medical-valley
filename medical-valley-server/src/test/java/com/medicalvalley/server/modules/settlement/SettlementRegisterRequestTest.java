package com.medicalvalley.server.modules.settlement;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 注册请求 Bean Validation 约束的纯单元测试，不依赖数据库。 */
class SettlementRegisterRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private boolean valid(SettlementRegisterRequest request) {
        return validator.validate(request).isEmpty();
    }

    @Test void blankAndNullFieldsAreRejected() {
        assertFalse(valid(new SettlementRegisterRequest(null, "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("  ", "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", null, "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "   ", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "测试企业", null, "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "测试企业", "联系人", " ")));
    }

    @Test void weakPasswordAndIllegalAccountAreRejected() {
        // 空白密码之外，短密码同样不允许注册
        assertFalse(valid(new SettlementRegisterRequest("account_1", "12345", "测试企业", "联系人", "13800000000")));
        // 账号长度与字符约束
        assertFalse(valid(new SettlementRegisterRequest("ab", "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("a".repeat(65), "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("acc-1 x", "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("账号一", "Test123456-Strong", "测试企业", "联系人", "13800000000")));
    }

    @Test void overLengthFieldsAreRejected() {
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "企".repeat(129), "联系人", "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "测试企业", "联".repeat(33), "13800000000")));
        assertFalse(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "测试企业", "联系人", "1".repeat(21))));
    }

    @Test void validRequestPasses() {
        assertTrue(valid(new SettlementRegisterRequest("account_1", "Test123456-Strong", "测试企业", "联系人", "13800000000")));
        assertTrue(valid(new SettlementRegisterRequest("Acc09_", "Strong example passphrase", "测试企业", "联系人", "02112345678")));
    }
}
