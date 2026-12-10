package com.example.jsouphelper;

import java.util.Map;

/**
 * 类功能：单次请求的不可变描述。

 * headers / cookies / formData 接受任意 Map，传 null 表示"用默认"或"不需要"。
 * cookies 非 null 时 OkHttp 的 CookieJar 会直接回写这个 map；
 * 若是不可变 Map，回写被安全忽略（只读模式），不会崩。

 * jsonBody 非 null 表示 POST 以 JSON 发送（Content-Type: application/json）；
 * 此时 formData 即使有值也会被忽略（JSON 优先）。
 */
public class RequestSpec {

    private final String url;
    private final String method;
    private final Map<String, String> headers;
    private final Map<String, String> cookies;
    private final Map<String, String> formData;
    private final String jsonBody;              // JSON POST 时使用；null 表示走 form 或不带 body
    private final RequestConfig requestConfig;
    private final RetryConfig retryConfig;
    private final HttpBackend backend;
    private final ResponseAcceptor responseAcceptor;

    public RequestSpec(String url, String method,
                       Map<String, String> headers,
                       Map<String, String> cookies,
                       Map<String, String> formData,
                       String jsonBody,
                       RequestConfig requestConfig,
                       RetryConfig retryConfig,
                       HttpBackend backend,
                       ResponseAcceptor responseAcceptor) {
        this.url = url;
        this.method = method;
        this.headers = headers;
        this.cookies = cookies;
        this.formData = formData;
        this.jsonBody = jsonBody;
        this.requestConfig = requestConfig;
        this.retryConfig = retryConfig;
        this.backend = backend;
        this.responseAcceptor = responseAcceptor;
    }

    public String getUrl() { return url; }
    public String getMethod() { return method; }
    public Map<String, String> getHeaders() { return headers; }
    public Map<String, String> getCookies() { return cookies; }
    public Map<String, String> getFormData() { return formData; }
    public String getJsonBody() { return jsonBody; }
    public RequestConfig getRequestConfig() { return requestConfig; }
    public RetryConfig getRetryConfig() { return retryConfig; }
    public HttpBackend getBackend() { return backend; }
    public ResponseAcceptor getResponseAcceptor() { return responseAcceptor; }
    public boolean isPost() { return "POST".equalsIgnoreCase(method); }
    public boolean hasJsonBody() { return jsonBody != null; }
}