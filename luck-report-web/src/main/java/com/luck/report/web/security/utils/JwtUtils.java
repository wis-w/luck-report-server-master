package com.luck.report.web.security.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 轻量 JWT 工具（HS256），仅依赖 JDK 与 Jackson。
 *
 * @author wyg
 * @since 2026-11-27
 */
public final class JwtUtils {

    private static final Logger log = LoggerFactory.getLogger(JwtUtils.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private JwtUtils() {
    }

    /**
     * 签发 token。
     *
     * @param userId    用户ID
     * @param username  用户名
     * @param secret    密钥
     * @param ttlMillis 有效期（毫秒）
     * @return token 字符串
     */
    public static String createToken(String userId, String username, String secret, long ttlMillis) {
        try {
            long now = System.currentTimeMillis();
            Map<String, Object> payload = new LinkedHashMap<String, Object>();
            payload.put("sub", userId);
            payload.put("name", username);
            payload.put("iat", now / 1000);
            payload.put("exp", (now + ttlMillis) / 1000);
            String header = ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String body = ENCODER.encodeToString(MAPPER.writeValueAsBytes(payload));
            String content = header + "." + body;
            String token = content + "." + sign(content, secret);
            log.debug("[LuckReport-JWT] 签发访问令牌成功: userId={}, ttlMillis={}", userId, ttlMillis);
            return token;
        } catch (Exception e) {
            log.error("[LuckReport-JWT] 签发访问令牌失败: userId={}", userId, e);
            throw new IllegalStateException("Failed to create token", e);
        }
    }

    /**
     * 校验 token 并返回 payload；无效、过期或验签失败返回 null。
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> verify(String token, String secret) {
        if (token == null || token.isEmpty() || secret == null) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            log.debug("[LuckReport-JWT] 访问令牌格式无效");
            return null;
        }
        try {
            String content = parts[0] + "." + parts[1];
            String expected = sign(content, secret);
            // 使用常量时间比较，降低签名比对过程中的时序攻击风险。
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                log.debug("[LuckReport-JWT] 访问令牌签名校验失败");
                return null;
            }
            Map<String, Object> payload =
                    MAPPER.readValue(DECODER.decode(parts[1]), Map.class);
            // exp 必须是数字型时间戳，缺失或格式错误均视为无效令牌。
            Object exp = payload.get("exp");
            long nowSeconds = System.currentTimeMillis() / 1000;
            if (!(exp instanceof Number) || ((Number) exp).longValue() <= nowSeconds) {
                log.debug("[LuckReport-JWT] 访问令牌已过期或缺少有效过期时间");
                return null;
            }
            log.debug("[LuckReport-JWT] 访问令牌校验成功");
            return payload;
        } catch (Exception e) {
            log.debug("[LuckReport-JWT] 访问令牌解析失败", e);
            return null;
        }
    }

    private static String sign(String content, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return ENCODER.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
    }
}