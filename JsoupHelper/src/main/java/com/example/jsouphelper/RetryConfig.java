package com.example.jsouphelper;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 类功能：重试配置。

 * 所有字段都由 HttpDocumentHelper 的重试循环真实消费。
 * ResponseAcceptor 的内容级拒绝由 withRetry 循环直接控制，不经过本类的 shouldRetryException。
 */
public class RetryConfig {

    /** 最大重试次数（不含首次）。默认 3 表示最多请求 4 次 */
    private final int maxRetries;

    /** 首次重试前等待毫秒，默认 1000 */
    private final int initialDelayMs;

    /** 指数退避乘数。第 n 次重试等待 = initialDelayMs * multiplier^n */
    private final float backoffMultiplier;

    /** 单次等待上限毫秒，防止指数爆炸。默认 15000 */
    private final int maxDelayMs;

    /** 超时是否重试，默认 true */
    private final boolean retryOnTimeout;

    /** 5xx 是否重试，默认 true */
    private final boolean retryOnServerError;

    /** 4xx 是否重试，默认 false */
    private final boolean retryOnClientError;

    /** 其它网络异常是否重试，默认 true */
    private final boolean retryOnNetworkError;

    /** 显式可重试状态码，默认 {408, 429, 500, 502, 503, 504} */
    private final int[] retryableStatusCodes;

    private RetryConfig(Builder b) {
        this.maxRetries = b.maxRetries;
        this.initialDelayMs = b.initialDelayMs;
        this.backoffMultiplier = b.backoffMultiplier;
        this.maxDelayMs = b.maxDelayMs;
        this.retryOnTimeout = b.retryOnTimeout;
        this.retryOnServerError = b.retryOnServerError;
        this.retryOnClientError = b.retryOnClientError;
        this.retryOnNetworkError = b.retryOnNetworkError;
        this.retryableStatusCodes = b.retryableStatusCodes != null
                ? Arrays.copyOf(b.retryableStatusCodes, b.retryableStatusCodes.length)
                : new int[]{408, 429, 500, 502, 503, 504};
    }

    public int getMaxRetries() { return maxRetries; }
    public int getInitialDelayMs() { return initialDelayMs; }
    public float getBackoffMultiplier() { return backoffMultiplier; }
    public int getMaxDelayMs() { return maxDelayMs; }
    public boolean isRetryOnTimeout() { return retryOnTimeout; }
    public boolean isRetryOnServerError() { return retryOnServerError; }
    public boolean isRetryOnClientError() { return retryOnClientError; }
    public boolean isRetryOnNetworkError() { return retryOnNetworkError; }
    public int[] getRetryableStatusCodes() {
        return Arrays.copyOf(retryableStatusCodes, retryableStatusCodes.length);
    }

    /** 该状态码是否应该重试（显式列表优先，其次 5xx / 4xx 分组开关） */
    public boolean shouldRetryStatus(int code) {
        if (code < 400) return false;
        for (int c : retryableStatusCodes) if (c == code) return true;
        if (code >= 500 && code < 600) return retryOnServerError;
        if (code >= 400 && code < 500) return retryOnClientError;
        return false;
    }

    /**
     * 该异常是否应该重试。
     * CANCELED / RESPONSE_REJECTED / INTERRUPTED / INVALID_REQUEST / PARSE / RETRY_EXHAUSTED 一律不重试。
     */
    public boolean shouldRetryException(HttpException e) {
        switch (e.getKind()) {
            case TIMEOUT:            return retryOnTimeout;
            case NETWORK:            return retryOnNetworkError;
            case HTTP_STATUS:        return shouldRetryStatus(e.getStatusCode());
            case CANCELED:
            case RESPONSE_REJECTED:
            case INTERRUPTED:
            case INVALID_REQUEST:
            case PARSE:
            case RETRY_EXHAUSTED:
            default:                 return false;
        }
    }

    /** 第 attempt 次重试前应等待的毫秒数（0-based），含 ±20% 抖动 */
    public long delayMs(int attempt) {
        long base = (long) (initialDelayMs * Math.pow(backoffMultiplier, attempt));
        if (base > maxDelayMs) base = maxDelayMs;
        long jitterRange = base / 5;   // ±20%
        if (jitterRange <= 0) return base;
        long jitter = ThreadLocalRandom.current().nextLong(-jitterRange, jitterRange + 1);
        return base + jitter;
    }

    public static class Builder {

        /** 最大重试次数，默认 3 */
        private int maxRetries = 3;

        /** 首次等待毫秒，默认 1000 */
        private int initialDelayMs = 1000;

        /** 指数退避乘数，默认 2.0 */
        private float backoffMultiplier = 2.0f;

        /** 单次等待上限毫秒，默认 15000 */
        private int maxDelayMs = 15000;

        /** 超时是否重试，默认 true */
        private boolean retryOnTimeout = true;

        /** 5xx 是否重试，默认 true */
        private boolean retryOnServerError = true;

        /** 4xx 是否重试，默认 false */
        private boolean retryOnClientError = false;

        /** 其它网络异常是否重试，默认 true */
        private boolean retryOnNetworkError = true;

        /** 显式可重试状态码，默认 {408, 429, 500, 502, 503, 504} */
        private int[] retryableStatusCodes = {408, 429, 500, 502, 503, 504};

        /** 设置最大重试次数（不含首次） */
        public Builder setMaxRetries(int v) { this.maxRetries = v; return this; }

        /** 设置首次重试前等待毫秒 */
        public Builder setInitialDelayMs(int v) { this.initialDelayMs = v; return this; }

        /** 设置指数退避乘数 */
        public Builder setBackoffMultiplier(float v) { this.backoffMultiplier = v; return this; }

        /** 设置单次等待上限毫秒 */
        public Builder setMaxDelayMs(int v) { this.maxDelayMs = v; return this; }

        /** 设置超时是否重试 */
        public Builder setRetryOnTimeout(boolean v) { this.retryOnTimeout = v; return this; }

        /** 设置 5xx 是否重试 */
        public Builder setRetryOnServerError(boolean v) { this.retryOnServerError = v; return this; }

        /** 设置 4xx 是否重试 */
        public Builder setRetryOnClientError(boolean v) { this.retryOnClientError = v; return this; }

        /** 设置其它网络异常是否重试 */
        public Builder setRetryOnNetworkError(boolean v) { this.retryOnNetworkError = v; return this; }

        /** 显式指定可重试状态码（覆盖默认列表，不是追加） */
        public Builder setRetryableStatusCodes(int... v) { this.retryableStatusCodes = v; return this; }

        public RetryConfig build() { return new RetryConfig(this); }
    }
}