package com.example.jsouphelper;

import android.util.Log;

import java.util.Map;

/**
 * 全局配置类（配置中心）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 统一管理所有默认配置（请求 / 重试 / Cookie / HTTP 实现）
 * 2) 支持 OkHttp / Jsoup 双实现兜底
 * 3) 支持运行时热更新配置

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 业务层只关心“我要什么”，不关心“怎么实现”
 * - 可以在不重启应用的情况下切换 HTTP 实现
 * - 可以在出现问题时一键回退到 Jsoup.connect()

 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * GlobalConfig config = new GlobalConfig.Builder()
 *         .setUseOkHttp(true)
 *         .setFallbackToJsoup(true)
 *         .setDefaultRequestConfig(ConfigFactory.createApiRequestConfig())
 *         .setDefaultRetryConfig(ConfigFactory.createApiRetryConfig())
 *         .build();

 * JsoupDocumentHelper.setGlobalConfig(config);

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public class GlobalConfig {

    private static final String TAG = "GlobalConfig";

    /** 是否使用 OkHttp（false 则回退到 Jsoup.connect） */
    private final boolean useOkHttp;

    /** 是否允许在 OkHttp 失败时回退到 Jsoup */
    private final boolean fallbackToJsoup;

    /** 默认请求配置 */
    private final RequestConfig defaultRequestConfig;

    /** 默认重试配置 */
    private final RetryConfig defaultRetryConfig;

    /** Cookie 配置 */
    private final CookieConfig cookieConfig;

    /**
     * 私有构造函数
     *
     * @param builder Builder 实例
     */
    private GlobalConfig(Builder builder) {
        this.useOkHttp = builder.useOkHttp;
        this.fallbackToJsoup = builder.fallbackToJsoup;
        this.defaultRequestConfig = builder.defaultRequestConfig;
        this.defaultRetryConfig = builder.defaultRetryConfig;
        this.cookieConfig = builder.cookieConfig;

        Log.i(TAG, "GlobalConfig initialized: useOkHttp=" + useOkHttp
                + ", fallbackToJsoup=" + fallbackToJsoup);
    }

    /**
     * 获取默认全局配置（安全兜底）
     *
     * @return 默认配置
     */
    public static GlobalConfig getDefault() {
        return new Builder()
                .setUseOkHttp(true)
                .setFallbackToJsoup(true)
                .setDefaultRequestConfig(ConfigFactory.createDesktopRequestConfig())
                .setDefaultRetryConfig(ConfigFactory.createApiRetryConfig())
                .setCookieConfig(new CookieConfig.Builder().build())
                .build();
    }

    // ======================= Getter =======================

    public boolean isUseOkHttp() {
        return useOkHttp;
    }

    public boolean isFallbackToJsoup() {
        return fallbackToJsoup;
    }

    public RequestConfig getDefaultRequestConfig() {
        return defaultRequestConfig;
    }

    public RetryConfig getDefaultRetryConfig() {
        return defaultRetryConfig;
    }

    public CookieConfig getCookieConfig() {
        return cookieConfig;
    }

    // ======================= Builder =======================

    /**
     * 全局配置构建器
     */
    public static class Builder {

        private boolean useOkHttp = true;
        private boolean fallbackToJsoup = true;

        private RequestConfig defaultRequestConfig =
                ConfigFactory.createDesktopRequestConfig();

        private RetryConfig defaultRetryConfig =
                ConfigFactory.createApiRetryConfig();

        private CookieConfig cookieConfig =
                new CookieConfig.Builder().build();

        public Builder setUseOkHttp(boolean useOkHttp) {
            this.useOkHttp = useOkHttp;
            return this;
        }

        public Builder setFallbackToJsoup(boolean fallbackToJsoup) {
            this.fallbackToJsoup = fallbackToJsoup;
            return this;
        }

        public Builder setDefaultRequestConfig(RequestConfig config) {
            this.defaultRequestConfig = config;
            return this;
        }

        public Builder setDefaultRetryConfig(RetryConfig config) {
            this.defaultRetryConfig = config;
            return this;
        }

        public Builder setCookieConfig(CookieConfig config) {
            this.cookieConfig = config;
            return this;
        }

        public GlobalConfig build() {
            return new GlobalConfig(this);
        }
    }

    // ======================= CookieConfig =======================

    /**
     * Cookie 配置类

     * 说明：
     * - 不直接持有 Cookie 数据
     * - 只描述 Cookie 行为
     */
    public static class CookieConfig {

        /** 是否启用 Cookie */
        private final boolean enabled;

        /** Cookie 存储（业务层传入） */
        private final Map<String, String> cookieStore;

        private CookieConfig(Builder builder) {
            this.enabled = builder.enabled;
            this.cookieStore = builder.cookieStore;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public Map<String, String> getCookieStore() {
            return cookieStore;
        }

        public static class Builder {

            private boolean enabled = true;
            private Map<String, String> cookieStore;

            public Builder setEnabled(boolean enabled) {
                this.enabled = enabled;
                return this;
            }

            public Builder setCookieStore(Map<String, String> cookieStore) {
                this.cookieStore = cookieStore;
                return this;
            }

            public CookieConfig build() {
                return new CookieConfig(this);
            }
        }
    }
}