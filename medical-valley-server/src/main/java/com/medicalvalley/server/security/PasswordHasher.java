package com.medicalvalley.server.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.stereotype.Component;

/**
 * 密码哈希工具类。
 * 使用PBKDF2WithHmacSHA256算法对密码进行安全哈希处理，
 * 支持盐值生成、密码验证和哈希升级检查。
 */
@Component
public class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;
    private static final String PREFIX = "pbkdf2";

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 对明文密码进行哈希处理。
     * @param rawPassword 明文密码
     * @return 哈希后的密码字符串，格式为 pbkdf2$迭代次数$盐值$哈希值
     */
    public String hash(String rawPassword) {
        byte[] salt = new byte[SALT_LENGTH];
        secureRandom.nextBytes(salt);
        byte[] hash = derive(rawPassword, salt, ITERATIONS);
        return String.join(
            "$",
            PREFIX,
            String.valueOf(ITERATIONS),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(hash)
        );
    }

    /**
     * 验证明文密码与存储的哈希值是否匹配。
     * @param rawPassword 明文密码
     * @param storedValue 存储的哈希密码值
     * @return 匹配返回true，否则返回false
     */
    public boolean matches(String rawPassword, String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            return false;
        }

        if (!storedValue.startsWith(PREFIX + "$")) {
            return storedValue.equals(rawPassword);
        }

        String[] parts = storedValue.split("\\$");
        if (parts.length != 4) {
            return false;
        }

        int iterations = Integer.parseInt(parts[1]);
        byte[] salt = Base64.getDecoder().decode(parts[2]);
        byte[] expected = Base64.getDecoder().decode(parts[3]);
        byte[] actual = derive(rawPassword, salt, iterations);
        return constantTimeEquals(expected, actual);
    }

    /**
     * 检查存储的密码哈希是否需要升级。
     * 当密码使用旧算法或旧迭代次数时返回true。
     * @param storedValue 存储的哈希密码值
     * @return 需要升级返回true，否则返回false
     */
    public boolean needsUpgrade(String storedValue) {
        return storedValue == null || !storedValue.startsWith(PREFIX + "$");
    }

    /**
     * 使用PBKDF2算法派生密钥哈希值。
     * @param rawPassword 明文密码
     * @param salt 盐值
     * @param iterations 迭代次数
     * @return 哈希后的字节数组
     */
    private byte[] derive(String rawPassword, byte[] salt, int iterations) {
        try {
            KeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, KEY_LENGTH);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception exception) {
            throw new IllegalStateException("密码哈希计算失败", exception);
        }
    }

    /**
     * 使用常数时间比较两个字节数组是否相等。
     * 用于防止时序攻击。
     * @param expected 期望的字节数组
     * @param actual 实际的字节数组
     * @return 相等返回true，否则返回false
     */
    private boolean constantTimeEquals(byte[] expected, byte[] actual) {
        if (expected.length != actual.length) {
            return false;
        }

        int diff = 0;
        for (int index = 0; index < expected.length; index++) {
            diff |= expected[index] ^ actual[index];
        }
        return diff == 0;
    }
}
