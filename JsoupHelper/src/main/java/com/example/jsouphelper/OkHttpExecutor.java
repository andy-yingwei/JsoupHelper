package com.example.jsouphelper;

import android.util.Log;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

/**
 * 类功能：OkHttp 执行器（同步 + 异步）。

 * 关键设计：
 * 1) 所有请求共用一个 baseClient，共享连接池 / 线程池
 * 2) 每次请求 newBuilder() 派生轻量 client，应用本次请求的 timeout
 * 3) UA 由 FingerprintHelper.resolveUserAgent 统一解析
 * 4) Header 合并优先级：业务 headers > RequestConfig.customHeaders > 指纹 > UA
 * 5) POST 支持 form 表单（FormBody）和 JSON 字符串（RequestBody），JSON 优先
 * 6) 响应携带 originalUrl 与 finalUrl（跟随后重定向）
 * 7) 异步返回 Cancelable，支持 Call.cancel() 真正中断网络 I/O
 */
public class OkHttpExecutor {

    private static final String TAG = "OkHttpExecutor";

    /** JSON 请求体媒体类型 */
    private static final MediaType JSON_TYPE =
            MediaType.parse("application/json; charset=utf-8");

    private final GlobalConfig config;
    private final OkHttpClient baseClient;

    public OkHttpExecutor(GlobalConfig config) {
        this.config = config;
        RequestConfig rc = config.getDefaultRequestConfig();
        this.baseClient = new OkHttpClient.Builder()
                .connectTimeout(rc.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .readTimeout(rc.getReadTimeoutMs(), TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build();
    }

    /** 同步执行：阻塞当前线程，返回 HttpResult（backend=OK_HTTP，含 originalUrl / finalUrl） */
    public HttpResult execute(RequestSpec spec) throws HttpException {
        Request request = buildRequest(spec);
        if (config.isDebug()) logRequest(spec, request);

        long start = System.currentTimeMillis();
        try (okhttp3.Response resp = callClient(spec).newCall(request).execute()) {
            int code = resp.code();
            Map<String, List<String>> hdrs = toMultiMap(resp.headers());
            String body = resp.body() != null ? resp.body().string() : "";
            long cost = System.currentTimeMillis() - start;
            // 重定向后的最终 URL（resp.request() 是跟随 redirect 后的请求）
            String finalUrl = resp.request().url().toString();

            if (config.isDebug()) logResponse(spec, finalUrl, code, cost, body);

            Document doc = Jsoup.parse(body, finalUrl);
            return new HttpResult(doc, body, code, hdrs,
                    spec.getUrl(), finalUrl, cost, HttpBackend.OK_HTTP);
        } catch (InterruptedIOException e) {
            throw new HttpException(HttpException.Kind.TIMEOUT,
                    spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e);
        } catch (IOException e) {
            throw new HttpException(HttpException.Kind.NETWORK,
                    spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e);
        }
    }

    /**
     * 异步执行：OkHttp 原生 enqueue。
     *
     * @return Cancelable 句柄，可调用 cancel() 中断 I/O；取消后不会再回调
     */
    public Cancelable executeAsync(RequestSpec spec, Callback callback, Executor callbackExecutor) {
        Request request;
        try {
            request = buildRequest(spec);
        } catch (Exception e) {
            dispatch(callbackExecutor, () -> callback.onFailure(
                    new HttpException(HttpException.Kind.INVALID_REQUEST,
                            spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e)));
            return noopCancelable();
        }

        final Call call = callClient(spec).newCall(request);
        final long start = System.currentTimeMillis();

        call.enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                // 主动取消触发的 IOException，包成 CANCELED 且不再回调
                if (c.isCanceled()) {
                    if (config.isDebug()) Log.d(TAG, "async canceled: " + spec.getUrl());
                    return;
                }
                HttpException.Kind kind = (e instanceof InterruptedIOException)
                        ? HttpException.Kind.TIMEOUT : HttpException.Kind.NETWORK;
                HttpException he = new HttpException(kind, spec.getUrl(), spec.getMethod(),
                        -1, 1, e.getMessage(), e);
                if (config.isDebug()) Log.e(TAG, "async failure: " + he.getMessage(), e);
                dispatch(callbackExecutor, () -> callback.onFailure(he));
            }

            @Override
            public void onResponse(Call c, okhttp3.Response resp) {
                try {
                    int code = resp.code();
                    Map<String, List<String>> hdrs = toMultiMap(resp.headers());
                    ResponseBody rb = resp.body();
                    String body = rb != null ? rb.string() : "";
                    long cost = System.currentTimeMillis() - start;
                    String finalUrl = resp.request().url().toString();

                    Document doc = Jsoup.parse(body, finalUrl);
                    HttpResult r = new HttpResult(doc, body, code, hdrs,
                            spec.getUrl(), finalUrl, cost, HttpBackend.OK_HTTP);
                    if (config.isDebug()) {
                        Log.d(TAG, "async response " + finalUrl
                                + " HTTP " + code + " cost=" + cost + "ms");
                    }
                    dispatch(callbackExecutor, () -> callback.onSuccess(r));
                } catch (Exception e) {
                    HttpException he = new HttpException(HttpException.Kind.PARSE,
                            spec.getUrl(), spec.getMethod(), resp.code(), 1, e.getMessage(), e);
                    dispatch(callbackExecutor, () -> callback.onFailure(he));
                } finally {
                    resp.close();
                }
            }
        });

        return new Cancelable() {
            @Override public void cancel() { call.cancel(); }
            @Override public boolean isCanceled() { return call.isCanceled(); }
        };
    }

    /** 构造 OkHttp Request（header 合并 + JSON / 表单 body 选择） */
    private Request buildRequest(RequestSpec spec) {
        RequestConfig rc = spec.getRequestConfig();
        Map<String, String> mergedHeaders = mergeHeaders(rc, spec.getHeaders());

        Request.Builder b = new Request.Builder()
                .url(spec.getUrl())
                .headers(Headers.of(mergedHeaders));

        if (spec.isPost()) {
            RequestBody body;
            if (spec.hasJsonBody()) {
                // JSON 优先：走 RequestBody.create(String, MediaType)
                body = RequestBody.create(spec.getJsonBody(), JSON_TYPE);
            } else {
                FormBody.Builder form = new FormBody.Builder();
                if (spec.getFormData() != null) {
                    for (Map.Entry<String, String> e : spec.getFormData().entrySet()) {
                        if (e.getKey() != null) {
                            form.add(e.getKey(), e.getValue() != null ? e.getValue() : "");
                        }
                    }
                }
                body = form.build();
            }
            b.post(body);
        } else {
            b.get();
        }
        return b.build();
    }

    /** Header 合并：UA → 指纹 → 配置级 customHeaders → 业务单次 headers，后写覆盖前写，过滤 null */
    private Map<String, String> mergeHeaders(RequestConfig rc, Map<String, String> bizHeaders) {
        Map<String, String> out = new LinkedHashMap<>();

        out.put("User-Agent", FingerprintHelper.resolveUserAgent(rc));

        if (rc.isEnableFingerprint() && rc.getDeviceType() != RequestConfig.DeviceType.API) {
            FingerprintHelper.applyHeaders(out,
                    FingerprintHelper.generateFingerprintHeaders(rc.getDeviceType()));
        }

        for (Map.Entry<String, String> e : rc.getCustomHeaders().entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                out.put(e.getKey(), e.getValue());
            }
        }

        if (bizHeaders != null) {
            for (Map.Entry<String, String> e : bizHeaders.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    out.put(e.getKey(), e.getValue());
                }
            }
        }
        return out;
    }

    /** 派生带 CookieJar 的轻量 client，并应用本次请求的 timeout */
    private OkHttpClient callClient(RequestSpec spec) {
        RequestConfig rc = spec.getRequestConfig();
        Map<String, String> cookies = spec.getCookies() != null
                ? spec.getCookies() : new LinkedHashMap<>();
        return baseClient.newBuilder()
                .connectTimeout(rc.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .readTimeout(rc.getReadTimeoutMs(), TimeUnit.MILLISECONDS)
                .cookieJar(new CookieStoreBridge(cookies))
                .build();
    }

    private static Map<String, List<String>> toMultiMap(Headers h) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < h.size(); i++) {
            m.computeIfAbsent(h.name(i), k -> new ArrayList<>()).add(h.value(i));
        }
        return m;
    }

    private static String head(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n) + "...";
    }

    /**
     * 回调分发：优先交给业务 Executor。
     * 若 Executor 拒绝（RejectedExecutionException），在调用线程直接执行以兜底不丢回调。
     */
    private static void dispatch(Executor exec, Runnable r) {
        if (exec == null) { r.run(); return; }
        try {
            exec.execute(r);
        } catch (RejectedExecutionException e) {
            r.run();
        }
    }

    private static Cancelable noopCancelable() {
        return new Cancelable() {
            @Override public void cancel() { }
            @Override public boolean isCanceled() { return false; }
        };
    }

    private void logRequest(RequestSpec spec, Request request) {
        Log.d(TAG, "===== REQUEST =====");
        Log.d(TAG, spec.getMethod() + " " + spec.getUrl()
                + (spec.hasJsonBody() ? " (json body)" : ""));
        for (int i = 0; i < request.headers().size(); i++) {
            Log.d(TAG, "  " + request.headers().name(i) + ": " + request.headers().value(i));
        }
        Log.d(TAG, "==================");
    }

    private void logResponse(RequestSpec spec, String finalUrl, int code, long cost, String body) {
        Log.d(TAG, "===== RESPONSE " + finalUrl + " =====");
        Log.d(TAG, "HTTP " + code + " cost=" + cost + "ms bodyLen=" + body.length());
        if (!finalUrl.equals(spec.getUrl())) {
            Log.d(TAG, "重定向: " + spec.getUrl() + " → " + finalUrl);
        }
        if (code >= 400) Log.d(TAG, "body.head=" + head(body, 200));
        Log.d(TAG, "==================");
    }
}