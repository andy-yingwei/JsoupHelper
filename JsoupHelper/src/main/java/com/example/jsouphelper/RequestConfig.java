package com.example.jsouphelper;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 类功能：请求级配置。

 * 描述一次 HTTP 请求的"身份特征"：设备类型 / UA / 自定义 Header / 是否启用指纹 / 超时。
 * 不直接参与网络执行，只作为参数被 Executor 消费。

 * 使用方式：
 *   RequestConfig config = new RequestConfig.Builder()
 *           .setDeviceType(DeviceType.MOBILE)
 *           .setConnectTimeoutMs(10000)
 *           .build();
 *   HttpDocumentHelper.request(url).config(config).get();
 */
public class RequestConfig {

    /** 设备类型：影响 UA 池选择与指纹 Header 内容（DESKTOP / MOBILE / API） */
    private final DeviceType deviceType;

    /** 用户显式设置的 UA；为 null 时由 FingerprintHelper.resolveUserAgent 决定 */
    private final String userAgent;

    /** 用户在配置级别附加的自定义 Header（不可变 Map） */
    private final Map<String, String> customHeaders;

    /** 是否启用设备指纹（UA 池随机 + 浏览器风格 Header）；API 场景建议关闭 */
    private final boolean enableFingerprint;

    /** 连接超时（毫秒）；OkHttp 生效，Jsoup 无独立连接超时 */
    private final int connectTimeoutMs;

    /** 读取超时（毫秒）；两种后端都生效 */
    private final int readTimeoutMs;

    private RequestConfig(Builder b) {
        this.deviceType = b.deviceType;
        this.userAgent = b.userAgent;
        this.customHeaders = b.customHeaders != null
                ? Collections.unmodifiableMap(new HashMap<>(b.customHeaders))
                : Collections.emptyMap();
        this.enableFingerprint = b.enableFingerprint;
        this.connectTimeoutMs = b.connectTimeoutMs;
        this.readTimeoutMs = b.readTimeoutMs;
    }

    public DeviceType getDeviceType() { return deviceType; }
    public String getUserAgent() { return userAgent; }
    public Map<String, String> getCustomHeaders() { return customHeaders; }
    public boolean isEnableFingerprint() { return enableFingerprint; }
    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public int getReadTimeoutMs() { return readTimeoutMs; }

    public static class Builder {

        /** 设备类型，默认 DESKTOP */
        private DeviceType deviceType = DeviceType.DESKTOP;

        /** 用户 UA；默认 null（由 FingerprintHelper 决定） */
        private String userAgent = null;

        /** 配置级自定义 Header，默认无 */
        private Map<String, String> customHeaders;

        /** 是否启用指纹，默认 true（抓网页场景最常用） */
        private boolean enableFingerprint = true;

        /** 连接超时，默认 15000ms */
        private int connectTimeoutMs = 15000;

        /** 读取超时，默认 30000ms */
        private int readTimeoutMs = 30000;

        /** 设置设备类型（DESKTOP / MOBILE / API） */
        public Builder setDeviceType(DeviceType t) { this.deviceType = t; return this; }

        /** 设置 UA（显式设置后 FingerprintHelper 不再覆盖） */
        public Builder setUserAgent(String ua) { this.userAgent = ua; return this; }

        /** 批量设置配置级 Header（会被业务层单次 withHeaders 覆盖） */
        public Builder setCustomHeaders(Map<String, String> h) { this.customHeaders = h; return this; }

        /** 设置是否启用指纹（false 时 UA 走 LIB_UA，不发浏览器指纹头） */
        public Builder setEnableFingerprint(boolean e) { this.enableFingerprint = e; return this; }

        /** 设置连接超时（毫秒） */
        public Builder setConnectTimeoutMs(int ms) { this.connectTimeoutMs = ms; return this; }

        /** 设置读取超时（毫秒） */
        public Builder setReadTimeoutMs(int ms) { this.readTimeoutMs = ms; return this; }

        public RequestConfig build() { return new RequestConfig(this); }
    }

    public enum DeviceType { DESKTOP, MOBILE, API }
}