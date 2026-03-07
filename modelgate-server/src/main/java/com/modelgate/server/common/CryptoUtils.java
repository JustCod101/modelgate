package com.modelgate.server.common;

/**
 * 加解密工具类
 */
public final class CryptoUtils {

    private CryptoUtils() {}

    /**
     * SHA-256 哈希 — 用于 API Key 存储
     */
    public static String sha256(String input) {
        // TODO: 实现 SHA-256 哈希
        throw new UnsupportedOperationException("TODO");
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
