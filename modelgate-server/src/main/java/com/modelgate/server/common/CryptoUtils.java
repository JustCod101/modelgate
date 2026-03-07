package com.modelgate.server.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 加解密工具类
 */
public final class CryptoUtils {

    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private CryptoUtils() {}

    /**
     * SHA-256 哈希 — 用于 API Key 存储
     */
    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 算法不可用", e);
        }
    }

    private static String bytesToHex(byte[] bytes) {
        char[] hex = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            hex[i * 2] = HEX_CHARS[v >>> 4];
            hex[i * 2 + 1] = HEX_CHARS[v & 0x0F];
        }
        return new String(hex);
    }

    /**
     * AES 加密 — 用于加密存储模型提供商的 API Key
     */
    public static String aesEncrypt(String plainText, String secretKey) {
        // TODO: 实现 AES-256-GCM 加密
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * AES 解密
     */
    public static String aesDecrypt(String cipherText, String secretKey) {
        // TODO: 实现 AES-256-GCM 解密
        throw new UnsupportedOperationException("TODO");
    }
}
