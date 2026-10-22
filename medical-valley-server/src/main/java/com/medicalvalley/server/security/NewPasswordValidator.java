package com.medicalvalley.server.security;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class NewPasswordValidator implements ConstraintValidator<NewPassword,String> {
    @Override public boolean isValid(String value,ConstraintValidatorContext context) {
        if (value==null) return true; // 必填交由@NotBlank；Service也强制必填。
        try { NewPasswordPolicy.require(value,null); return true; }
        catch (IllegalArgumentException invalid) { return false; }
    }
}
