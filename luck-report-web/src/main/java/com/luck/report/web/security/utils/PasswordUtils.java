package com.luck.report.web.security.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码哈希工具（PBKDF2-HmacSHA256），格式：
 * {@code pbkdf2$迭代次数$saltHex$hashHex}。
 *
 * @author wyg
 * @since 2026-11-27
 */
public final class PasswordUtils {

    private static final Logger log = LoggerFactory.getLogger(PasswordUtils.class);

    private static final String PREFIX = "pbkdf2";

    private static final int ITERATIONS = 120000;

    private static final int KEY_LENGTH_BITS = 256;

    private static final int SALT_BYTES = 16;

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtils() {
    }

    /**
     * 生成密码哈希。
     */
    public static String hash(String rawPassword) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(rawPassword, salt);
        log.debug("[LuckReport-Password] 生成密码哈希成功");
        return PREFIX + "$" + ITERATIONS + "$" + toHex(salt) + "$" + toHex(hash);
    }

    /**
     * 校验密码是否匹配。
     */
    public static boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null) {
            return false;
        }
        // 存储格式异常时直接失败，避免解析异常被误判为有效密码。
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = fromHex(parts[2]);
            byte[] expected = fromHex(parts[3]);
            byte[] actual = pbkdf2(rawPassword, salt, iterations);
            // 常量时间比较可降低通过比对耗时推断密码哈希的风险。
            boolean matched = MessageDigest.isEqual(expected, actual);
            log.debug("[LuckReport-Password] 密码校验完成: matched={}", matched);
            return matched;
        } catch (Exception e) {
            log.warn("[LuckReport-Password] 密码校验失败，存储格式或算法异常", e);
            return false;
        }
    }

    private static byte[] pbkdf2(String rawPassword, byte[] salt) {
        return pbkdf2(rawPassword, salt, ITERATIONS);
    }

    private static byte[] pbkdf2(String rawPassword, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt,
                    iterations, KEY_LENGTH_BITS);
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash password", e);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static byte[] fromHex(String hex) {
        int len = hex.length();
        byte[] bytes = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            bytes[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return bytes;
    }

    /**
     * 生成 Base64 随机密钥，供部署时自定义 JWT secret 使用。
     */
    public static String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}