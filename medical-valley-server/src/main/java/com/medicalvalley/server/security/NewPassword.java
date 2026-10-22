package com.medicalvalley.server.security;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

/** code point规则不能用@Size的UTF16长度代替；账号相等规则仍由Service强制。 */
@Target({ElementType.FIELD,ElementType.PARAMETER,ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy=NewPasswordValidator.class)
public @interface NewPassword {
    String message() default "新密码须为15～128个字符，首尾无空白，且不能使用常见弱口令";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
