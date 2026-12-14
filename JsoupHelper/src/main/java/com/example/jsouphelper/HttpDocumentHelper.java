package com.example.jsouphelper;

import android.util.Log;

import org.jsoup.nodes.Document;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 类功能：对外唯一入口（Facade）。

 * 核心设计：
 * - 同步路径：统一走 withRetry（OkHttp / Jsoup 共用同一套重试策略）
 * - OkHttp 失败且 fallbackToJsoup=true 时自动回退 Jsoup 再重试一轮
 * - 异步路径：OkHttp 用原生 enqueue；Jsoup 用回调池跑同步任务
 * - 异步返回 Cancelable，业务层可在 onDestroy 主动取消

 * 关于 ResponseAcceptor：
 * - 同步路径在 withRetry 循环内生效，拒绝后按 RetryConfig.delayMs 重试
 * - 异步路径不重试；拒绝即视为失败，走 fallback 或 onFailure
 * - acceptor 抛异常视为拒绝，记日志，不中断流程

 * 关于取消与重试等待：
 * - 异步 Jsoup 路径的退避等待分段（50ms）检查取消标志，cancel() 后能快速退出
 * - 同步路径无取消句柄，sleep 保持原语义
 */
public class HttpDocumentHelper {

    private static final String TAG = "HttpDocumentHelper";

    /** 取消检查步长：退避等待期间每 50ms 检查一次取消标志 */
    private static final long CANCEL_CHECK_STEP_MS = 50;

    private static volatile GlobalConfig globalConfig = GlobalConfig.getDefault();
    private static volatile OkHttpExecutor okHttpExecutor = new OkHttpExecutor(globalConfig);
    private static volatile JsoupExecutor jsoupExecutor = new JsoupExecutor(globalConfig);

    private static final ExecutorService callbackPool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "http-cb");
        t.setDaemon(true);
        return t;
    });

    private HttpDocumentHelper() {}

    public static void setGlobalConfig(GlobalConfig config) {
        globalConfig = config;
        okHttpExecutor = new OkHttpExecutor(config);
        jsoupExecutor = new JsoupExecutor(config);
    }

    public static GlobalConfig getGlobalConfig() { return globalConfig; }

    public static RequestBuilder request(String url) {
        ValidationUtils.validateUrl(url);
        return new RequestBuilder(url);
    }

    public static Document getDocument(String url) throws HttpException {
        return request(url).get();
    }

    // ============ 流式 Builder ============

    public static class RequestBuilder {

        private final String url;
        private Map<String, String> headers;
        private Map<String, String> cookies;
        private Map<String, String> formData;
        private String jsonBody;                     // JSON POST 时使用
        private RequestConfig requestConfig;
        private RetryConfig retryConfig;
        private HttpBackend backend;
        private ResponseAcceptor responseAcceptor;

        RequestBuilder(String url) { this.url = url; }

        /** 设置业务 header（HashMap / LinkedHashMap 均可，null 表示用默认） */
        public RequestBuilder withHeaders(Map<String, String> h) { this.headers = h; return this; }

        /** 设置业务 cookie（服务端 Set-Cookie 会回写此 map；不可变 map 回写被忽略） */
        public RequestBuilder withCookies(Map<String, String> c) { this.cookies = c; return this; }

        /** 设置 POST 表单（application/x-www-form-urlencoded）。与 withJson 互斥，JSON 优先 */
        public RequestBuilder withData(Map<String, String> d) { this.formData = d; return this; }

        /**
         * 设置 POST JSON 请求体（application/json）。
         * 与 withData 同时设置时，JSON 优先，formData 被忽略。
         */
        public RequestBuilder withJson(String jsonBody) { this.jsonBody = jsonBody; return this; }

        public RequestBuilder config(RequestConfig c) { this.requestConfig = c; return this; }
        public RequestBuilder retryConfig(RetryConfig r) { this.retryConfig = r; return this; }
        public RequestBuilder useOkHttp() { this.backend = HttpBackend.OK_HTTP; return this; }
        public RequestBuilder useJsoup() { this.backend = HttpBackend.JSOUP; return this; }

        /**
         * 设置内容级接受判定回调（可选）。
         * 返回 false 的响应视为无效，触发重试（同步）或失败（异步）。
         */
        public RequestBuilder responseAcceptor(ResponseAcceptor acceptor) {
            this.responseAcceptor = acceptor;
            return this;
        }

        // ---------- 同步 ----------

        /** 同步 GET，返回 Document */
        public Document get() throws HttpException { return execute("GET").getDocument(); }

        /** 同步 POST，返回 Document */
        public Document post() throws HttpException { return execute("POST").getDocument(); }

        /** 同步 GET，返回完整 HttpResult（含 originalUrl / finalUrl） */
        public HttpResult getResult() throws HttpException { return execute("GET"); }

        /** 同步 POST，返回完整 HttpResult */
        public HttpResult postResult() throws HttpException { return execute("POST"); }

        // ---------- 异步 ----------

        /**
         * 异步 GET，返回 Cancelable 句柄。
         * 取消后不会再回调 onSuccess / onFailure。
         */
        public Cancelable getAsync(Callback cb) { return executeAsync("GET", cb); }

        /**
         * 异步 POST，返回 Cancelable 句柄。
         * 取消后不会再回调 onSuccess / onFailure。
         */
        public Cancelable postAsync(Callback cb) { return executeAsync("POST", cb); }

        // ---------- 内部 ----------

        private RequestSpec buildSpec(String method) {
            GlobalConfig gc = globalConfig;
            // withData 与 withJson 同时设置时，JSON 优先并提示
            if (jsonBody != null && formData != null && gc.isDebug()) {
                Log.w(TAG, "withData 与 withJson 同时设置，将使用 JSON 忽略 formData: " + url);
            }
            return new RequestSpec(
                    url, method, headers, cookies, formData, jsonBody,
                    requestConfig != null ? requestConfig : gc.getDefaultRequestConfig(),
                    retryConfig != null ? retryConfig : gc.getDefaultRetryConfig(),
                    backend, responseAcceptor
            );
        }

        private HttpResult execute(String method) throws HttpException {
            return doRequest(buildSpec(method));
        }

        private Cancelable executeAsync(String method, Callback cb) {
            final RequestSpec spec = buildSpec(method);
            final GlobalConfig gc = globalConfig;
            final HttpBackend eff = effBackend(spec, gc);
            final AtomicBoolean canceled = new AtomicBoolean(false);

            if (eff == HttpBackend.JSOUP) {
                callbackPool.execute(() -> {
                    if (canceled.get()) return;
                    try {
                        HttpResult r = withRetry(spec, () -> {
                            if (canceled.get()) throw canceledException(spec);
                            return jsoupExecutor.execute(spec);
                        }, gc, canceled);
                        if (canceled.get()) return;
                        cb.onSuccess(r);
                    } catch (HttpException e) {
                        if (canceled.get() || e.getKind() == HttpException.Kind.CANCELED) return;
                        cb.onFailure(e);
                    }
                });
                return new Cancelable() {
                    @Override public void cancel() { canceled.set(true); }
                    @Override public boolean isCanceled() { return canceled.get(); }
                };
            }

            // OkHttp 原生异步
            final Cancelable okCancel = okHttpExecutor.executeAsync(spec, new Callback() {
                @Override
                public void onSuccess(HttpResult r) {
                    if (canceled.get()) return;
                    ResponseAcceptor acceptor = spec.getResponseAcceptor();
                    if (acceptor != null && !safeAccept(acceptor, r, gc)) {
                        HttpException rejected = new HttpException(
                                HttpException.Kind.RESPONSE_REJECTED,
                                spec.getUrl(), spec.getMethod(), r.getStatusCode(),
                                1, "异步响应被 acceptor 拒绝", null);
                        onFailure(rejected);
                        return;
                    }
                    cb.onSuccess(r);
                }

                @Override
                public void onFailure(com.example.jsouphelper.HttpException e) {
                    if (canceled.get() || e.getKind() == HttpException.Kind.CANCELED) return;
                    if (gc.isFallbackToJsoup() && shouldFallback(e)) {
                        if (gc.isDebug()) Log.w(TAG, "async OkHttp failed, fallback to Jsoup: " + e.getMessage());
                        callbackPool.execute(() -> {
                            if (canceled.get()) return;
                            try {
                                HttpResult r = withRetry(spec, () -> {
                                    if (canceled.get()) throw canceledException(spec);
                                    return jsoupExecutor.execute(spec);
                                }, gc, canceled);
                                if (canceled.get()) return;
                                cb.onSuccess(r);
                            } catch (HttpException e2) {
                                if (canceled.get() || e2.getKind() == HttpException.Kind.CANCELED) return;
                                cb.onFailure(e2);
                            }
                        });
                    } else {
                        cb.onFailure(e);
                    }
                }
            }, callbackPool);

            return new Cancelable() {
                @Override
                public void cancel() {
                    canceled.set(true);
                    okCancel.cancel();
                }
                @Override
                public boolean isCanceled() { return canceled.get(); }
            };
        }
    }

    // ============ 同步执行 + 重试 ============

    private static HttpResult doRequest(RequestSpec spec) throws HttpException {
        GlobalConfig gc = globalConfig;
        HttpBackend eff = effBackend(spec, gc);

        if (eff == HttpBackend.JSOUP) {
            return withRetry(spec, () -> jsoupExecutor.execute(spec), gc, null);
        }

        try {
            return withRetry(spec, () -> okHttpExecutor.execute(spec), gc, null);
        } catch (HttpException e) {
            if (gc.isFallbackToJsoup() && shouldFallback(e)) {
                if (gc.isDebug()) Log.w(TAG, "OkHttp failed, fallback to Jsoup: " + e.getMessage());
                return withRetry(spec, () -> jsoupExecutor.execute(spec), gc, null);
            }
            throw e;
        }
    }

    private interface ThrowingSupplier { HttpResult get() throws HttpException; }

    /**
     * 重试循环：由 RetryConfig 决定重试与否 / 延迟多少。
     * 判定顺序：异常 → 状态码 → acceptor 内容级判定。
     *
     * @param canceled 取消标志；同步路径传 null，异步路径传入以在退避等待期间快速响应取消
     */
    private static HttpResult withRetry(RequestSpec spec, ThrowingSupplier supplier,
                                        GlobalConfig gc, AtomicBoolean canceled)
            throws HttpException {
        RetryConfig rc = spec.getRetryConfig();
        ResponseAcceptor acceptor = spec.getResponseAcceptor();
        int max = rc.getMaxRetries();
        HttpException last = null;

        for (int attempt = 0; attempt <= max; attempt++) {
            if (canceled != null && canceled.get()) throw canceledException(spec);

            HttpResult resp;

            try {
                resp = supplier.get();
            } catch (HttpException e) {
                if (e.getKind() == HttpException.Kind.CANCELED) throw e;   // 取消直接抛
                last = e;
                if (canceled != null && canceled.get()) throw canceledException(spec);
                if (attempt >= max) {
                    if (rc.shouldRetryException(e)) {
                        throw new HttpException(HttpException.Kind.RETRY_EXHAUSTED,
                                spec.getUrl(), spec.getMethod(), e.getStatusCode(),
                                max + 1, "重试次数耗尽: " + e.getMessage(), e);
                    }
                    throw e;
                }
                if (!rc.shouldRetryException(e)) throw e;

                long delay = rc.delayMs(attempt);
                if (gc.isDebug()) {
                    Log.d(TAG, "第 " + (attempt + 1) + " 次失败 (" + e.getKind()
                            + ")，" + delay + "ms 后重试 | " + e.getMessage());
                }
                sleep(delay, spec, canceled);
                continue;
            }

            // 状态码级重试
            if (attempt < max && rc.shouldRetryStatus(resp.getStatusCode())) {
                long delay = rc.delayMs(attempt);
                if (gc.isDebug()) {
                    Log.d(TAG, "HTTP " + resp.getStatusCode() + " 可重试，第 "
                            + (attempt + 1) + " 次失败，" + delay + "ms 后重试");
                }
                sleep(delay, spec, canceled);
                continue;
            }

            // 内容级判定
            if (acceptor != null && !safeAccept(acceptor, resp, gc)) {
                if (attempt < max) {
                    long delay = rc.delayMs(attempt);
                    if (gc.isDebug()) {
                        Log.d(TAG, "第 " + (attempt + 1) + " 次响应被 acceptor 拒绝，"
                                + delay + "ms 后重试");
                    }
                    sleep(delay, spec, canceled);
                    continue;
                }
                throw new HttpException(HttpException.Kind.RESPONSE_REJECTED,
                        spec.getUrl(), spec.getMethod(), resp.getStatusCode(),
                        max + 1, "响应被 acceptor 拒绝，重试耗尽", null);
            }

            return resp;
        }

        if (last != null) throw last;
        throw new HttpException(HttpException.Kind.UNKNOWN, spec.getUrl(), spec.getMethod(),
                -1, max + 1, "未知错误", null);
    }

    private static HttpException canceledException(RequestSpec spec) {
        return new HttpException(HttpException.Kind.CANCELED,
                spec.getUrl(), spec.getMethod(), -1, 1, "请求已取消", null);
    }

    private static boolean safeAccept(ResponseAcceptor acceptor, HttpResult r, GlobalConfig gc) {
        try {
            return acceptor.accept(r);
        } catch (Exception e) {
            if (gc.isDebug()) Log.e(TAG, "ResponseAcceptor 抛异常，视为拒绝", e);
            return false;
        }
    }

    /**
     * 退避等待。
     * - canceled == null（同步路径）：直接 Thread.sleep，保持原语义
     * - canceled != null（异步路径）：分段 sleep，期间检查取消标志，取消后立即抛出 CANCELED
     */
    private static void sleep(long ms, RequestSpec spec, AtomicBoolean canceled) throws HttpException {
        if (canceled == null) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new HttpException(HttpException.Kind.INTERRUPTED,
                        spec.getUrl(), spec.getMethod(), -1, 1, "线程被中断", ie);
            }
            return;
        }

        long remaining = ms;
        while (remaining > 0) {
            if (canceled.get()) throw canceledException(spec);
            long s = Math.min(CANCEL_CHECK_STEP_MS, remaining);
            try {
                Thread.sleep(s);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new HttpException(HttpException.Kind.INTERRUPTED,
                        spec.getUrl(), spec.getMethod(), -1, 1, "线程被中断", ie);
            }
            remaining -= s;
        }
        if (canceled.get()) throw canceledException(spec);
    }

    private static HttpBackend effBackend(RequestSpec spec, GlobalConfig gc) {
        if (spec.getBackend() == null || spec.getBackend() == HttpBackend.AUTO) {
            return gc.getBackend() == HttpBackend.AUTO ? HttpBackend.OK_HTTP : gc.getBackend();
        }
        return spec.getBackend();
    }

    private static boolean shouldFallback(HttpException e) {
        return e.getKind() != HttpException.Kind.INVALID_REQUEST
                && e.getKind() != HttpException.Kind.INTERRUPTED
                && e.getKind() != HttpException.Kind.CANCELED;
    }
}