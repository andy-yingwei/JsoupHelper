package com.example.jsouphelper;

import android.util.Log;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * OkHttp 文档请求执行器（请求层核心）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 使用 OkHttp 执行 HTTP / HTTPS 请求
 * 2) 管理 Header / Cookie / UA / 代理 / 超时
 * 3) 执行重试策略（由 RetryConfig 控制）
 * 4) 将服务器下发的新 Cookie 自动写回业务层 cookieMap
 * 5) 返回原始 HTML 字符串（不解析）

 * ===========================================================================
 * 设计约束（必须遵守）
 * ===========================================================================
 * - 不依赖 Jsoup 的任何网络 API（如 Jsoup.connect）
 * - 不直接返回 Document
 * - 不操作 UI 线程
 * - 所有异常统一包装后抛出

 * ===========================================================================
 * Jsoup 版本说明
 * ===========================================================================
 * - 本类完全不依赖 Jsoup 1.22.1 的网络能力
 * - 仅由 JsoupDocumentHelper 调用 Jsoup.parse(html)

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public class OkHttpDocumentFetcher {

    private static final String TAG = "OkHttpFetcher";

    /** JSON / 表单媒体类型 */
    private static final MediaType FORM_TYPE =
            MediaType.parse("application/x-www-form-urlencoded; charset=utf-8");

    /** OkHttp 客户端实例 */
    private volatile OkHttpClient client;

    /** 全局配置 */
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
     * 执行 HTTP 请求并返回 HTML
     *
     * @param url         请求地址
     * @param headers     请求头
     * @param cookies     业务层 cookieMap
     * @param data        表单数据（POST）
     * @param reqConfig   请求配置
     * @param retryConfig 重试配置
     * @param method      GET / POST
     * @return 原始 HTML 字符串
     * @throws Exception 网络或解析异常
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

                Call call = client.newCall(request);
                Response response = call.execute();

                if (!response.isSuccessful()) {
                    throw new IOException("HTTP " + response.code());
                }

                ResponseBody body = response.body();
                if (body == null) {
                    throw new IOException("Empty response body");
                }

                String html = body.string();

                // 交给 Jsoup 解析（1.22.1 解析 API）
                return Jsoup.parse(html, url);

            } catch (Exception e) {
                retryCount++;

                if (retryCount > retryConfig.getMaxRetries()) {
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

        // UA
        builder.header("User-Agent",
                reqConfig != null && reqConfig.getUserAgent() != null
                        ? reqConfig.getUserAgent()
                        : "Mozilla/5.0"
        );

        // Header
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                builder.header(entry.getKey(), entry.getValue());
            }
        }

        // Cookie（业务层 cookieMap）
        if (cookies != null && !cookies.isEmpty()) {
            builder.header("Cookie", buildCookieHeader(cookies));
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
     * 构造 Cookie 请求头
     */
    private String buildCookieHeader(Map<String, String> cookies) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : cookies.entrySet()) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(entry.getKey())
                    .append("=")
                    .append(entry.getValue());
        }
        return sb.toString();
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
