package com.example.jsouphelper;

/**
 * 类功能：预置配置工厂。

 * 只提供"常用组合"，字段默认值交给各 Builder，避免三处重复定义导致不一致。
 * 业务层可以直接：
 *   RequestConfig api = ConfigFactory.createApiRequestConfig();
 *   RetryConfig fast = ConfigFactory.createStandardRetryConfig();
 */
public final class ConfigFactory {

    private ConfigFactory() {}

    /** 桌面浏览器抓网页配置：UA 从桌面池随机 + 完整浏览器指纹头 */
    public static RequestConfig createDesktopRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.DESKTOP)
                .setEnableFingerprint(true)
                .build();
    }

    /** 移动端抓 H5 配置：UA 从移动池随机 + 精简浏览器指纹头 */
    public static RequestConfig createMobileRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.MOBILE)
                .setEnableFingerprint(true)
                .build();
    }

    /** 后端 API 调用配置：不伪装浏览器，UA 走 LIB_UA，不发指纹头 */
    public static RequestConfig createApiRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.API)
                .setEnableFingerprint(false)
                .build();
    }

    /** 标准重试：3 次，1 秒起，指数退避 2.0x，4xx 不重试 */
    public static RetryConfig createStandardRetryConfig() {
        return new RetryConfig.Builder()
                .setMaxRetries(3)
                .setInitialDelayMs(1000)
                .setBackoffMultiplier(2.0f)
                .build();
    }

    /** API 重试：5 次，2 秒起，1.5x，覆盖 408/429/500/502/503/504/522 */
    public static RetryConfig createApiRetryConfig() {
        return new RetryConfig.Builder()
                .setMaxRetries(5)
                .setInitialDelayMs(2000)
                .setBackoffMultiplier(1.5f)
                .setRetryOnClientError(true)
                .setRetryableStatusCodes(408, 429, 500, 502, 503, 504, 522)
                .build();
    }
}