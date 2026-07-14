package com.example.jsouphelper;

import android.util.Log;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * OkHttp 文档请求执行器（请求层核心）
 *
 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 使用 OkHttp 执行 HTTP / HTTPS 请求
 * 2) 管理 Header / Cookie / UA / 超时
 * 3) 执行重试策略（由 RetryConfig 控制）
 * 4) 将服务器下发的新 Cookie 自动写回业务层 cookieMap
 * 5) 返回解析后的 Document（Jsoup.parse）
 *
 * ===========================================================================
 * 设计约束（必须遵守）
 * ===========================================================================
 * - 不依赖 Jsoup 的任何网络 API（如 Jsoup.connect）
 * - 所有异常统一包装后抛出
 *
 * ===========================================================================
 * Jsoup 行为对齐说明（非常重要）
 * ===========================================================================
 * 本实现刻意对齐 Jsoup.connect() 的以下行为：
 *
 * 1. ignoreHttpErrors = true
 *    - 即使返回 403 / 406 / 429，仍然继续读取 body
 *
 * 2. ignoreContentType = true
 *    - 不校验 Content-Type，任何响应都交给 Jsoup 解析
 *
 * 3. 超时由 OkHttp 客户端统一控制
 *
 * ===========================================================================
 * Debug Header 打印说明
 * ===========================================================================
 * - Header 打印由 GlobalConfig#isDebugHeaders() 统一控制
 * - 支持运行时热更新
 * - 关闭时无日志、无性能损耗
 *
 * ===========================================================================
 *
 * @author 开发者
 * @version 2.3.0（运行时 Debug Header 开关）
 */
public class OkHttpDocumentFetcher {

    private static final String TAG = "OkHttpFetcher";

    /** JSON / 表单媒体类型 */
    private static final MediaType FORM_TYPE =
            MediaType.parse("application/x-www-form-urlencoded; charset=utf-8");

    /** OkHttp 客户端实例 */
    private volatile OkHttpClient client;

    /** 全局配置（含 debugHeaders 开关） */
    private volatile GlobalConfig globalConfig;

    /**
     * 构造函数
     *
     * @param config 全局配置
     */
    public OkHttpDocumentFetcher(GlobalConfig config) {
        this.globalConfig = config;
        rebuildClient(config);
    }

    /**
     * 更新全局配置（热更新）
     *
     * @param config 新配置
     */
    public void updateConfig(GlobalConfig config) {
        this.globalConfig = config;
        rebuildClient(config);
    }

    /**
     * 重建 OkHttp 客户端
     */
    private synchronized void rebuildClient(GlobalConfig config) {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true);

        // CookieJar 桥接（业务层 cookieMap ↔ OkHttp）
        builder.cookieJar(new CookieBridgeJar(
                config.getCookieConfig() != null
                        ? config.getCookieConfig().getCookieStore()
                        : null
        ));

        this.client = builder.build();
    }

    /**
     * 执行 HTTP 请求并返回 Document
     */
    public Document fetch(
            String url,
            Map<String, String> headers,
            Map<String, String> cookies,
            Map<String, String> data,
            RequestConfig reqConfig,
            RetryConfig retryConfig,
            String method
    ) throws Exception {

        int retryCount = 0;

        while (true) {
            try {
                Request request = buildRequest(
                        url, headers, cookies, data, reqConfig, method
                );

                // ============================================================
                // Debug：打印真实 Request Header
                // ============================================================
                if (isDebugHeaders()) {
                    logRequestHeaders(request);
                }

                Call call = client.newCall(request);
                Response response = call.execute();

                // ============================================================
                // Debug：打印 Response Code + Header
                // ============================================================
                if (isDebugHeaders()) {
                    logResponseHeaders(response);
                }

                ResponseBody body = response.body();
                if (body == null) {
                    throw new IOException("Empty response body");
                }

                String html = body.string();

                Log.d(TAG, "HTTP " + response.code()
                        + " url=" + url
                        + " bodyLength=" + html.length());

                return Jsoup.parse(html, url);

            } catch (Exception e) {
                retryCount++;

                if (retryCount > retryConfig.getMaxRetries()) {
                    Log.e(TAG, "已达最大重试次数：" + retryConfig.getMaxRetries());
                    throw e;
                }

                long delay = retryConfig.getInitialDelayMs()
                        * (long) Math.pow(retryConfig.getBackoffMultiplier(), retryCount - 1);

                Log.w(TAG, "请求失败，准备第 " + retryCount + " 次重试，延迟 " + delay + "ms");

                try {
                    Thread.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ie;
                }
            }
        }
    }

    /**
     * ============================================================
     * 是否开启 Header 调试日志（运行时动态）
     * ============================================================
     */
    private boolean isDebugHeaders() {
        return globalConfig != null && globalConfig.isDebugHeaders();
    }

    /**
     * ============================================================
     * 打印真实发出去的 Request Header
     * ============================================================
     */
    private void logRequestHeaders(Request request) {
        Log.d(TAG, "===== REQUEST HEADERS =====");
        Log.d(TAG, request.method() + " " + request.url());

        Headers headers = request.headers();
        for (int i = 0; i < headers.size(); i++) {
            String name = headers.name(i);
            String value = headers.value(i);

            // Cookie 单独高亮（方便排查）
            if ("Cookie".equalsIgnoreCase(name)) {
                Log.d(TAG, "  " + name + ": [cookie]");
            } else {
                Log.d(TAG, "  " + name + ": " + value);
            }
        }
        Log.d(TAG, "===========================");
    }

    /**
     * ============================================================
     * 打印 Response Header
     * ============================================================
     */
    private void logResponseHeaders(Response response) {
        Log.d(TAG, "===== RESPONSE HEADERS =====");
        Log.d(TAG, "HTTP " + response.code() + " " + response.message());

        Headers headers = response.headers();
        for (int i = 0; i < headers.size(); i++) {
            String name = headers.name(i);
            String value = headers.value(i);

            // Set-Cookie 单独高亮
            if ("Set-Cookie".equalsIgnoreCase(name)) {
                Log.d(TAG, "  " + name + ": [set-cookie]");
            } else {
                Log.d(TAG, "  " + name + ": " + value);
            }
        }
        Log.d(TAG, "===========================");
    }

    /**
     * 构建 OkHttp Request
     */
    private Request buildRequest(
            String url,
            Map<String, String> headers,
            Map<String, String> cookies,
            Map<String, String> data,
            RequestConfig reqConfig,
            String method
    ) {

        Request.Builder builder = new Request.Builder()
                .url(url);

        // User-Agent
        builder.header("User-Agent",
                reqConfig != null && reqConfig.getUserAgent() != null
                        ? reqConfig.getUserAgent()
                        : "Mozilla/5.0"
        );

        // 业务层 Header
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                builder.header(entry.getKey(), entry.getValue());
            }
        }

        // Method
        if ("POST".equalsIgnoreCase(method)) {
            RequestBody body = null;
            if (data != null && !data.isEmpty()) {
                body = RequestBody.create(buildFormData(data), FORM_TYPE);
            }
            builder.post(body != null ? body : RequestBody.create("", FORM_TYPE));
        } else {
            builder.get();
        }

        return builder.build();
    }

    /**
     * 构造 POST 表单数据
     */
    private String buildFormData(Map<String, String> data) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (sb.length() > 0) {
                sb.append("&");
            }
            sb.append(entry.getKey())
                    .append("=")
                    .append(entry.getValue());
        }
        return sb.toString();
    }
}
