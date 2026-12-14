package com.example.jsouphelper;

import org.jsoup.nodes.Document;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 类功能：一次 HTTP 请求的响应封装。

 * 字段说明：
 * - document / rawHtml：解析后的 Document 与原始 HTML
 * - statusCode / headers / costMs：状态码、响应头、耗时
 * - backend：实际发这次请求的执行器（OK_HTTP / JSOUP），含 fallback 后的真实路径
 * - originalUrl：你请求时传入的 URL
 * - finalUrl：跟随重定向后的最终 URL（未重定向时等于 originalUrl）

 * getUrl() 返回 finalUrl 以保持向后兼容；
 * 需要区分原始与最终时，用 getOriginalUrl() / getUrl()。
 */
public class HttpResult {

    private final Document document;
    private final String rawHtml;
    private final int statusCode;
    private final Map<String, List<String>> headers;
    private final String originalUrl;
    private final String finalUrl;
    private final long costMs;
    private final HttpBackend backend;

    public HttpResult(Document document, String rawHtml, int statusCode,
                      Map<String, List<String>> headers,
                      String originalUrl, String finalUrl,
                      long costMs, HttpBackend backend) {
        this.document = document;
        this.rawHtml = rawHtml;
        this.statusCode = statusCode;
        this.headers = headers;
        this.originalUrl = originalUrl;
        this.finalUrl = finalUrl;
        this.costMs = costMs;
        this.backend = backend;
    }

    public Document getDocument() { return document; }
    public String getRawHtml() { return rawHtml; }
    public int getStatusCode() { return statusCode; }

    /**
     * 响应头（防御性浅拷贝：调用方修改 Map 结构不影响内部；value List 应视为只读）。
     * headers 为 null 时返回 null，保持原有语义。
     */
    public Map<String, List<String>> getHeaders() {
        return headers != null ? new LinkedHashMap<>(headers) : null;
    }

    /** 跟随重定向后的最终 URL（向后兼容：与旧版 getUrl() 语义一致） */
    public String getUrl() { return finalUrl; }

    /** 你调用时传入的原始 URL */
    public String getOriginalUrl() { return originalUrl; }

    public long getCostMs() { return costMs; }
    public HttpBackend getBackend() { return backend; }
    public boolean isSuccessful() { return statusCode >= 200 && statusCode < 300; }

    /**
     * 按名称取响应头的第一个值（大小写不敏感）。
     * HTTP 规范中 header 名不区分大小写，服务端写法不可控，用本方法取最稳。
     *
     * @return 不存在时返回 null
     */
    public String getHeader(String name) {
        List<String> vals = getHeadersByName(name);
        return (vals != null && !vals.isEmpty()) ? vals.get(0) : null;
    }

    /**
     * 按名称取响应头的所有值（大小写不敏感）。
     * 同名多值场景（如多个 Set-Cookie）用本方法。
     *
     * @return 不存在时返回 null（而不是空 List，便于区分"没有这个 header"和"header 值为空"）
     */
    public List<String> getHeadersByName(String name) {
        if (headers == null || name == null) return null;
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) {
                return e.getValue();
            }
        }
        return null;
    }
}