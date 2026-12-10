package com.example.jsouphelper;

/**
 * 类功能：全局配置中心。

 * 集中管理默认后端、是否回退 Jsoup、默认请求配置、默认重试配置、调试开关。
 * debug=true 时才会打印请求 / 响应 / 重试等调试信息，默认 false。

 * 使用方式：
 *   HttpDocumentHelper.setGlobalConfig(
 *       new GlobalConfig.Builder()
 *           .setBackend(HttpBackend.OK_HTTP)
 *           .setFallbackToJsoup(true)
 *           .setDebug(BuildConfig.DEBUG)
 *           .build());
 */
public class GlobalConfig {

    /** 默认后端：AUTO / OK_HTTP / JSOUP（AUTO 时仍走 OK_HTTP） */
    private final HttpBackend backend;

    /** OkHttp 失败后是否自动回退 Jsoup（同步路径生效，异步路径仅失败后回退一次） */
    private final boolean fallbackToJsoup;

    /** 默认请求配置（业务层没指定时使用） */
    private final RequestConfig defaultRequestConfig;

    /** 默认重试配置（业务层没指定时使用） */
    private final RetryConfig defaultRetryConfig;

    /** 调试总开关：true 时打印请求 / 响应 / 重试日志，默认 false */
    private final boolean debug;

    private GlobalConfig(Builder b) {
        this.backend = b.backend;
        this.fallbackToJsoup = b.fallbackToJsoup;
        this.defaultRequestConfig = b.defaultRequestConfig;
        this.defaultRetryConfig = b.defaultRetryConfig;
        this.debug = b.debug;
    }

    /** 默认配置（OK_HTTP + 回退 Jsoup + 标准重试 + 关闭调试） */
    public static GlobalConfig getDefault() {
        return new Builder().build();
    }

    public HttpBackend getBackend() { return backend; }
    public boolean isFallbackToJsoup() { return fallbackToJsoup; }
    public RequestConfig getDefaultRequestConfig() { return defaultRequestConfig; }
    public RetryConfig getDefaultRetryConfig() { return defaultRetryConfig; }
    public boolean isDebug() { return debug; }

    public static class Builder {

        /** 默认后端，默认 OK_HTTP */
        private HttpBackend backend = HttpBackend.OK_HTTP;

        /** OkHttp 失败后是否自动回退 Jsoup，默认 true */
        private boolean fallbackToJsoup = true;

        /** 默认请求配置，默认桌面浏览器配置 */
        private RequestConfig defaultRequestConfig = ConfigFactory.createDesktopRequestConfig();

        /** 默认重试配置，默认标准重试（3 次 / 1s / 2.0x） */
        private RetryConfig defaultRetryConfig = ConfigFactory.createStandardRetryConfig();

        /** 调试开关，默认 false */
        private boolean debug = false;

        /** 设置默认后端 */
        public Builder setBackend(HttpBackend b) { this.backend = b; return this; }

        /** 设置 OkHttp 失败后是否回退 Jsoup */
        public Builder setFallbackToJsoup(boolean f) { this.fallbackToJsoup = f; return this; }

        /** 设置默认请求配置 */
        public Builder setDefaultRequestConfig(RequestConfig c) { this.defaultRequestConfig = c; return this; }

        /** 设置默认重试配置 */
        public Builder setDefaultRetryConfig(RetryConfig c) { this.defaultRetryConfig = c; return this; }

        /** 设置调试总开关（建议传 BuildConfig.DEBUG） */
        public Builder setDebug(boolean d) { this.debug = d; return this; }

        public GlobalConfig build() { return new GlobalConfig(this); }
    }
}
