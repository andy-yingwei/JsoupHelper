package com.example.jsouphelper;

/**
 * 类功能：统一网络异常。

 * 通过 kind / statusCode / attempt 三个字段，业务层可以精确判断失败原因，
 * 无需再解析异常 message 字符串。
 */
public class HttpException extends Exception {

    public enum Kind {
        /** 连接失败、DNS 失败、无网络 */
        NETWORK,
        /** 读 / 写 / 连接超时 */
        TIMEOUT,
        /** 非 2xx 响应码 */
        HTTP_STATUS,
        /** 响应内容被 ResponseAcceptor 拒绝且重试耗尽（如 CF 拦截、反爬页、空数据） */
        RESPONSE_REJECTED,
        /** Jsoup 解析失败 */
        PARSE,
        /** URL / 参数非法（不重试） */
        INVALID_REQUEST,
        /** 线程被中断（不重试） */
        INTERRUPTED,
        /** 请求被业务层主动取消（不重试，不再回调） */
        CANCELED,
        /** 重试次数耗尽 */
        RETRY_EXHAUSTED,
        /** 未知 */
        UNKNOWN
    }

    private final Kind kind;
    private final String url;
    private final String method;
    private final int statusCode;
    private final int attempt;

    public HttpException(Kind kind, String url, String method, int statusCode,
                         int attempt, String message, Throwable cause) {
        super(buildMsg(kind, url, method, statusCode, attempt, message), cause);
        this.kind = kind;
        this.url = url;
        this.method = method;
        this.statusCode = statusCode;
        this.attempt = attempt;
    }

    private static String buildMsg(Kind k, String url, String method,
                                   int code, int attempt, String msg) {
        StringBuilder sb = new StringBuilder("[")
                .append(k).append("] ").append(method).append(' ').append(url)
                .append(" status=").append(code)
                .append(" attempt=").append(attempt);
        if (msg != null && !msg.isEmpty()) sb.append(" | ").append(msg);
        return sb.toString();
    }

    public Kind getKind() { return kind; }
    public String getUrl() { return url; }
    public String getMethod() { return method; }
    public int getStatusCode() { return statusCode; }
    public int getAttempt() { return attempt; }
}