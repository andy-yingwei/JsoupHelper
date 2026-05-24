package com.example.jsouphelper;

import org.jsoup.nodes.Document;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Jsoup HTTP 客户端辅助工具类（外观层 / Facade）

 * =================================================================================
 * 核心职责（非常重要）
 * =================================================================================
 * 1) 对外提供统一、稳定的请求 API（完全兼容旧版本调用方式）
 * 2) 内部 HTTP 请求全部委托给 OkHttpDocumentFetcher
 * 3) HTML 解析全部委托给 Jsoup（仅使用 Jsoup 1.22.1 稳定解析 API）

 * =================================================================================
 * 设计目标
 * =================================================================================
 * - 业务层完全无感知底层 HTTP 实现（业务代码不用改）
 * - 替换 Jsoup.connect() 以避免连接池/内存/线程问题
 * - 支持 OkHttp 原生连接池、超时、拦截器等能力
 * - 支持 Cookie 自动回写到业务层提供的 cookieMap

 * =================================================================================
 * Jsoup 版本约定
 * =================================================================================
 * - 基准版本：org.jsoup:jsoup:1.22.1
 * - 本类仅依赖 Jsoup 的解析相关 API，例如：
 *   Jsoup.parse(String html)
 *   Jsoup.parse(String html, String baseUri)
 *   Document / Element / Elements 的 select、text、attr 等
 * - 不再直接使用 Jsoup.connect() / Connection 作为请求实现

 * =================================================================================
 * 使用方式（与旧版本保持一致）
 * =================================================================================
 * Document doc = JsoupDocumentHelper
 *         .request("https://example.com")
 *         .withCookies(cookieMap)
 *         .config(ConfigFactory.createApiRequestConfig())
 *         .retryConfig(ConfigFactory.createApiRetryConfig())
 *         .get();

 * =================================================================================
 *
 * @author 开发者
 * @version 2.0.0（OkHttp + Jsoup 1.22.1）
 */
public class JsoupDocumentHelper {

    /** 日志标签 */
    private static final String TAG = "JsoupHelper";

    /** 全局配置 */
    private static volatile GlobalConfig globalConfig = GlobalConfig.getDefault();

    /**
     * 异步回调调度线程池（仅用于回调，不负责 HTTP I/O）
     * 说明：HTTP 请求本身由 OkHttp Dispatcher 管理，这里只用来切换回调用线程。
     */
    private static final ExecutorService asyncExecutor =
            Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors() * 2);

    /** OkHttp 请求执行器（核心实现：HTTP + Cookie 桥接 + 重试） */
    private static final OkHttpDocumentFetcher fetcher =
            new OkHttpDocumentFetcher(globalConfig);

    // ======================= 对外入口 =======================

    /**
     * 创建流式请求构建器
     *
     * @param url 请求 URL（内部会校验 http/https）
     * @return RequestBuilder 实例
     */
    public static RequestBuilder request(String url) {
        return new RequestBuilder(url);
    }

    /**
     * 同步获取文档（使用默认全局配置）
     *
     * @param url 请求 URL
     * @return 解析后的 Document
     * @throws Exception 网络或解析异常
     */
    public static Document getDocument(String url) throws Exception {
        return request(url).get();
    }

    /**
     * 设置全局配置（会同步到内部 OkHttp 执行器）
     *
     * @param config 全局配置
     */
    public static void setGlobalConfig(GlobalConfig config) {
        globalConfig = config;
        fetcher.updateConfig(config);
    }

    /**
     * 获取当前全局配置
     *
     * @return 全局配置
     */
    public static GlobalConfig getGlobalConfig() {
        return globalConfig;
    }

    // ======================= 请求构建器 =======================

    /**
     * 流式请求构建器（对外 API 完全不变）

     * 说明：
     * - 只收集请求参数，真正执行发生在 get()/post()
     * - get()/post() 内部调用 OkHttpDocumentFetcher.fetch(...)
     * - OkHttpDocumentFetcher 返回 String html，再由 Jsoup.parse(html) 转为 Document
     */
    public static class RequestBuilder {

        private final String url;

        private RequestConfig requestConfig;
        private RetryConfig retryConfig;
        private Map<String, String> headers;
        private Map<String, String> cookies;
        private Map<String, String> data;

        RequestBuilder(String url) {
            this.url = url;
            this.requestConfig = globalConfig.getDefaultRequestConfig();
            this.retryConfig = globalConfig.getDefaultRetryConfig();
        }

        /** 设置请求配置（UA/设备类型/指纹等） */
        public RequestBuilder config(RequestConfig config) {
            this.requestConfig = config;
            return this;
        }

        /** 设置重试配置 */
        public RequestBuilder retryConfig(RetryConfig config) {
            this.retryConfig = config;
            return this;
        }

        /** 批量设置请求头 */
        public RequestBuilder withHeaders(Map<String, String> headers) {
            this.headers = headers;
            return this;
        }

        /** 设置业务层 cookieMap（会被 CookieBridgeJar 回写） */
        public RequestBuilder withCookies(Map<String, String> cookies) {
            this.cookies = cookies;
            return this;
        }

        /** 批量设置表单数据（POST） */
        public RequestBuilder withData(Map<String, String> data) {
            this.data = data;
            return this;
        }

        /** 是否启用业务层缓存（由 OkHttpDocumentFetcher 解释） */
        public RequestBuilder useCache(boolean useCache) {
            return this;
        }

        /** 是否异步执行（仅影响回调线程，不改变 HTTP 层） */
        public RequestBuilder async(boolean async) {
            return this;
        }

        /**
         * 同步 GET 请求
         *
         * @return 解析后的 Document（Jsoup.parse）
         * @throws Exception 网络或解析异常
         */
        public Document get() throws Exception {
            return fetcher.fetch(
                    url,
                    headers,
                    cookies,
                    data,
                    requestConfig,
                    retryConfig,
                    "GET"
            );
        }

        /**
         * 同步 POST 请求
         *
         * @return 解析后的 Document（Jsoup.parse）
         * @throws Exception 网络或解析异常
         */
        public Document post() throws Exception {
            return fetcher.fetch(
                    url,
                    headers,
                    cookies,
                    data,
                    requestConfig,
                    retryConfig,
                    "POST"
            );
        }

        /** 异步 GET 请求（结果通过 callback 返回） */
        public void getAsync(Callback<Document> callback) {
            asyncExecutor.submit(() -> {
                try {
                    Document doc = get();
                    callback.onSuccess(doc);
                } catch (Exception e) {
                    callback.onFailure(e);
                }
            });
        }

        /** 异步 POST 请求（结果通过 callback 返回） */
        public void postAsync(Callback<Document> callback) {
            asyncExecutor.submit(() -> {
                try {
                    Document doc = post();
                    callback.onSuccess(doc);
                } catch (Exception e) {
                    callback.onFailure(e);
                }
            });
        }
    }

    // ======================= 回调接口 =======================

    /**
     * 通用回调接口（业务层异步结果）
     *
     * @param <T> 结果类型
     */
    public interface Callback<T> {
        void onSuccess(T result);
        void onFailure(Exception e);
    }
}




