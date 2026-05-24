package com.example.jsouphelper;

import java.util.Arrays;

/**
 * 重试配置类（重试策略配置）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 定义一次请求在失败时的重试行为
 * 2) 控制重试次数、延迟、退避策略
 * 3) 精确控制哪些 HTTP 状态码允许重试

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 与具体 HTTP 实现解耦
 * - 可被 OkHttp / Jsoup 共用
 * - 对业务层语义清晰

 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * RetryConfig retry = new RetryConfig.Builder()
 *         .setMaxRetries(5)
 *         .setInitialDelayMs(1000)
 *         .setBackoffMultiplier(2.0f)
 *         .setRetryAbleStatusCodes(408, 429, 500, 502, 503, 504)
 *         .build();

 * JsoupDocumentHelper.request(url)
 *         .retryConfig(retry)
 *         .get();

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public class RetryConfig {

    /** 最大重试次数 */
    private final int maxRetries;

    /** 初始延迟（毫秒） */
    private final int initialDelayMs;

    /** 退避乘数（指数退避） */
    private final float backoffMultiplier;

    /** 是否在超时后重试 */
    private final boolean retryOnTimeout;

    /** 是否在服务器错误时重试 */
    private final boolean retryOnServerError;

    /** 是否在客户端错误时重试 */
    private final boolean retryOnClientError;

    /** 是否在网络错误时重试 */
    private final boolean retryOnNetworkError;

    /** 可重试的 HTTP 状态码 */
    private final int[] retryAbleStatusCodes;

    /**
     * 私有构造函数
     *
     * @param builder Builder 实例
     */
    private RetryConfig(Builder builder) {
        this.maxRetries = builder.maxRetries;
        this.initialDelayMs = builder.initialDelayMs;
        this.backoffMultiplier = builder.backoffMultiplier;
        this.retryOnTimeout = builder.retryOnTimeout;
        this.retryOnServerError = builder.retryOnServerError;
        this.retryOnClientError = builder.retryOnClientError;
        this.retryOnNetworkError = builder.retryOnNetworkError;
        this.retryAbleStatusCodes = builder.retryAbleStatusCodes != null
                ? Arrays.copyOf(builder.retryAbleStatusCodes, builder.retryAbleStatusCodes.length)
                : new int[]{408, 429, 500, 502, 503, 504};
    }

    // ======================= Getter =======================

    public int getMaxRetries() {
        return maxRetries;
    }

    public int getInitialDelayMs() {
        return initialDelayMs;
    }

    public float getBackoffMultiplier() {
        return backoffMultiplier;
    }

    public boolean isRetryOnTimeout() {
        return retryOnTimeout;
    }

    public boolean isRetryOnServerError() {
        return retryOnServerError;
    }

    public boolean isRetryOnClientError() {
        return retryOnClientError;
    }

    public boolean isRetryOnNetworkError() {
        return retryOnNetworkError;
    }

    public int[] getRetryAbleStatusCodes() {
        return Arrays.copyOf(retryAbleStatusCodes, retryAbleStatusCodes.length);
    }

    // ======================= Builder =======================

    /**
     * 重试配置构建器
     */
    public static class Builder {

        private int maxRetries = 3;
        private int initialDelayMs = 1000;
        private float backoffMultiplier = 2.0f;

        private boolean retryOnTimeout = true;
        private boolean retryOnServerError = true;
        private boolean retryOnClientError = false;
        private boolean retryOnNetworkError = true;

        private int[] retryAbleStatusCodes = {
                408, 429, 500, 502, 503, 504
        };

        public Builder setMaxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public Builder setInitialDelayMs(int initialDelayMs) {
            this.initialDelayMs = initialDelayMs;
            return this;
        }

        public Builder setBackoffMultiplier(float backoffMultiplier) {
            this.backoffMultiplier = backoffMultiplier;
            return this;
        }

        public Builder setRetryOnTimeout(boolean retryOnTimeout) {
            this.retryOnTimeout = retryOnTimeout;
            return this;
        }

        public Builder setRetryOnServerError(boolean retryOnServerError) {
            this.retryOnServerError = retryOnServerError;
            return this;
        }

        public Builder setRetryOnClientError(boolean retryOnClientError) {
            this.retryOnClientError = retryOnClientError;
            return this;
        }

        public Builder setRetryOnNetworkError(boolean retryOnNetworkError) {
            this.retryOnNetworkError = retryOnNetworkError;
            return this;
        }

        public Builder setRetryAbleStatusCodes(int... statusCodes) {
            this.retryAbleStatusCodes = statusCodes;
            return this;
        }

        public RetryConfig build() {
            return new RetryConfig(this);
        }
    }
}
