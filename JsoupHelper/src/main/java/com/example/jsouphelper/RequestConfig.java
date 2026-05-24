package com.example.jsouphelper;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 请求配置类（请求级配置）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 描述一次 HTTP 请求的“身份特征”
 * 2) 控制 UA / 设备类型 / Header / 指纹
 * 3) 不直接参与网络请求执行

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 与 Jsoup.connect() 解耦
 * - 可被 OkHttp / Jsoup 共用
 * - 对业务层语义清晰

 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * RequestConfig config = new RequestConfig.Builder()
 *         .setDeviceType(DeviceType.MOBILE)
 *         .setEnableFingerprint(true)
 *         .setCustomHeaders(headers)
 *         .build();

 * JsoupDocumentHelper.request(url)
 *         .config(config)
 *         .get();

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public class RequestConfig {

    /** 设备类型 */
    private final DeviceType deviceType;

    /** User-Agent */
    private final String userAgent;

    /** 自定义请求头（不可变） */
    private final Map<String, String> customHeaders;

    /** 是否启用设备指纹 */
    private final boolean enableFingerprint;

    /** 是否为移动设备 */
    private final boolean isMobile;

    /**
     * 私有构造函数
     *
     * @param builder Builder 实例
     */
    private RequestConfig(Builder builder) {
        this.deviceType = builder.deviceType;
        this.userAgent = builder.userAgent;
        this.customHeaders = builder.customHeaders != null
                ? Collections.unmodifiableMap(new HashMap<>(builder.customHeaders))
                : Collections.emptyMap();
        this.enableFingerprint = builder.enableFingerprint;
        this.isMobile = builder.isMobile;
    }

    // ======================= Getter =======================

    public DeviceType getDeviceType() {
        return deviceType;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Map<String, String> getCustomHeaders() {
        return customHeaders;
    }

    public boolean isEnableFingerprint() {
        return enableFingerprint;
    }

    public boolean isMobile() {
        return isMobile;
    }

    // ======================= Builder =======================

    /**
     * 请求配置构建器
     */
    public static class Builder {

        private DeviceType deviceType = DeviceType.DESKTOP;
        private String userAgent =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36";

        private Map<String, String> customHeaders;
        private boolean enableFingerprint = false;
        private boolean isMobile = false;

        public Builder setDeviceType(DeviceType deviceType) {
            this.deviceType = deviceType;
            this.isMobile = (deviceType == DeviceType.MOBILE);
            return this;
        }

        public Builder setUserAgent(String userAgent) {
            this.userAgent = userAgent;
            return this;
        }

        public Builder setCustomHeaders(Map<String, String> customHeaders) {
            this.customHeaders = customHeaders;
            return this;
        }

        public Builder setEnableFingerprint(boolean enableFingerprint) {
            this.enableFingerprint = enableFingerprint;
            return this;
        }

        public Builder setMobile(boolean mobile) {
            this.isMobile = mobile;
            this.deviceType = mobile ? DeviceType.MOBILE : DeviceType.DESKTOP;
            return this;
        }

        public RequestConfig build() {
            return new RequestConfig(this);
        }
    }

    // ======================= 设备类型枚举 =======================

    /**
     * 设备类型枚举
     */
    public enum DeviceType {
        /** 桌面设备 */
        DESKTOP,
        /** 移动设备 */
        MOBILE,
        /** API 请求 */
        API
    }
}
