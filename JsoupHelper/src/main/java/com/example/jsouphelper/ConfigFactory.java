package com.example.jsouphelper;

/**
 * 配置工厂类（Config Factory）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 提供预定义的、可直接使用的配置实例
 * 2) 屏蔽 Builder 的复杂性
 * 3) 统一项目内的默认配置规范

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 业务层“拿来即用”
 * - 减少重复配置代码
 * - 后期统一调整默认值（只改这里）

 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * RequestConfig desktop = ConfigFactory.createDesktopRequestConfig();
 * RequestConfig mobile  = ConfigFactory.createMobileRequestConfig();
 * RequestConfig api     = ConfigFactory.createApiRequestConfig();

 * RetryConfig standard = ConfigFactory.createStandardRetryConfig();
 * RetryConfig aggressive = ConfigFactory.createApiRetryConfig();

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public final class ConfigFactory {

    /** 私有构造函数（工具类） */
    private ConfigFactory() {}

    // ======================= RequestConfig =======================

    /**
     * 创建桌面浏览器请求配置
     * 适用场景：
     * - PC 网页抓取
     * - 普通网站访问
     */
    public static RequestConfig createDesktopRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.DESKTOP)
                .setEnableFingerprint(true)
                .build();
    }

    /**
     * 创建移动端请求配置
     * 适用场景：
     * - H5 页面
     * - 移动端站点
     */
    public static RequestConfig createMobileRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.MOBILE)
                .setEnableFingerprint(true)
                .build();
    }

    /**
     * 创建 API 请求配置
     * 适用场景：
     * - 后端 API
     * - 接口调用
     */
    public static RequestConfig createApiRequestConfig() {
        return new RequestConfig.Builder()
                .setDeviceType(RequestConfig.DeviceType.API)
                .setEnableFingerprint(true)
                .build();
    }

    // ======================= RetryConfig =======================

    /**
     * 创建标准重试配置
     * 特点：
     * - 重试 3 次
     * - 1 秒起
     * - 指数退避
     */
    public static RetryConfig createStandardRetryConfig() {
        return new RetryConfig.Builder()
                .setMaxRetries(3)
                .setInitialDelayMs(1000)
                .setBackoffMultiplier(2.0f)
                .setRetryOnTimeout(true)
                .setRetryOnServerError(true)
                .setRetryOnClientError(false)
                .setRetryOnNetworkError(true)
                .build();
    }

    /**
     * 创建 API 重试配置（更激进）
     * 特点：
     * - 重试 5 次
     * - 2 秒起
     * - 覆盖更多状态码
     */
    public static RetryConfig createApiRetryConfig() {
        return new RetryConfig.Builder()
                .setMaxRetries(5)
                .setInitialDelayMs(2000)
                .setBackoffMultiplier(1.5f)
                .setRetryOnTimeout(true)
                .setRetryOnServerError(true)
                .setRetryOnClientError(true)
                .setRetryOnNetworkError(true)
                .setRetryAbleStatusCodes(
                        408, 429, 500, 502, 503, 504, 522
                )
                .build();
    }

    // ======================= GlobalConfig =======================

    /**
     * 创建默认全局配置
     * 说明：
     * - 启用 OkHttp
     * - 允许回退 Jsoup
     * - 使用桌面请求配置
     * - 使用 API 重试配置
     */
    public static GlobalConfig createDefaultGlobalConfig() {
        return new GlobalConfig.Builder()
                .setUseOkHttp(true)
                .setFallbackToJsoup(true)
                .setDefaultRequestConfig(createDesktopRequestConfig())
                .setDefaultRetryConfig(createApiRetryConfig())
                .build();
    }

    /**
     * 创建保守全局配置（低并发 / 低风险）
     */
    public static GlobalConfig createConservativeGlobalConfig() {
        return new GlobalConfig.Builder()
                .setUseOkHttp(true)
                .setFallbackToJsoup(true)
                .setDefaultRequestConfig(createMobileRequestConfig())
                .setDefaultRetryConfig(createStandardRetryConfig())
                .build();
    }
}
