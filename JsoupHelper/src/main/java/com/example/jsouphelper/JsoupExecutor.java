package com.example.jsouphelper;

import android.util.Log;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 类功能：原生 Jsoup 执行器（同步）。

 * 与 OkHttpExecutor 行为对齐：
 * - ignoreHttpErrors / ignoreContentType
 * - 统一 HttpException
 * - Cookie 回写业务层 map
 * - Header 合并 / null 过滤逻辑与 OkHttpExecutor 完全一致
 * - POST 支持 form 表单和 JSON 字符串（Jsoup 用 requestBody + Content-Type）
 * - 响应携带 originalUrl 与 finalUrl（raw.url() 是 redirect 后的最终 URL）
 */
public class JsoupExecutor {

    private static final String TAG = "JsoupExecutor";

    private final GlobalConfig config;

    public JsoupExecutor(GlobalConfig config) {
        this.config = config;
    }

    public HttpResult execute(RequestSpec spec) throws HttpException {
        RequestConfig rc = spec.getRequestConfig();
        long start = System.currentTimeMillis();
        try {
            Connection conn = Jsoup.connect(spec.getUrl())
                    .ignoreHttpErrors(true)
                    .ignoreContentType(true)
                    .timeout(rc.getReadTimeoutMs())
                    .maxBodySize(0);

            Map<String, String> merged = mergeHeaders(rc, spec.getHeaders());

            // JSON POST 时若业务未设 Content-Type，则设默认
            if (spec.isPost() && spec.hasJsonBody()) {
                boolean hasCt = false;
                for (String k : merged.keySet()) {
                    if (k != null && k.equalsIgnoreCase("Content-Type")) {
                        hasCt = true;
                        break;
                    }
                }
                if (!hasCt) {
                    merged.put("Content-Type", "application/json; charset=utf-8");
                }
            }
            conn.headers(merged);

            if (spec.getCookies() != null && !spec.getCookies().isEmpty()) {
                conn.cookies(spec.getCookies());
            }

            if (spec.isPost()) {
                conn.method(Connection.Method.POST);
                if (spec.hasJsonBody()) {
                    // Jsoup 1.15+ 支持直接设置请求体字符串
                    conn.requestBody(spec.getJsonBody());
                } else if (spec.getFormData() != null) {
                    for (Map.Entry<String, String> e : spec.getFormData().entrySet()) {
                        if (e.getKey() != null) {
                            conn.data(e.getKey(), e.getValue() != null ? e.getValue() : "");
                        }
                    }
                }
            } else {
                conn.method(Connection.Method.GET);
            }

            if (config.isDebug()) {
                Log.d(TAG, "===== JSOUP REQUEST =====");
                Log.d(TAG, spec.getMethod() + " " + spec.getUrl()
                        + (spec.hasJsonBody() ? " (json body)" : ""));
                for (Map.Entry<String, String> e : merged.entrySet()) {
                    Log.d(TAG, "  " + e.getKey() + ": " + e.getValue());
                }
                Log.d(TAG, "=========================");
            }

            Connection.Response raw = conn.execute();
            long cost = System.currentTimeMillis() - start;
            String body = raw.body();
            // raw.url() 返回跟随 redirect 后的最终 URL
            String finalUrl = raw.url().toString();
            Document doc = raw.parse();
            Map<String, List<String>> hdrs = new LinkedHashMap<>(raw.multiHeaders());

            if (spec.getCookies() != null) {
                try {
                    Map<String, String> setCookies = raw.cookies();
                    if (!setCookies.isEmpty()) {
                        spec.getCookies().putAll(setCookies);
                    }
                } catch (UnsupportedOperationException ignored) {
                }
            }

            if (config.isDebug()) {
                Log.d(TAG, "===== JSOUP RESPONSE =====");
                Log.d(TAG, "HTTP " + raw.statusCode() + " cost=" + cost + "ms bodyLen=" + body.length());
                if (!finalUrl.equals(spec.getUrl())) {
                    Log.d(TAG, "重定向: " + spec.getUrl() + " → " + finalUrl);
                }
                Log.d(TAG, "==========================");
            }
            return new HttpResult(doc, body, raw.statusCode(), hdrs,
                    spec.getUrl(), finalUrl, cost, HttpBackend.JSOUP);

        } catch (InterruptedIOException e) {
            throw new HttpException(HttpException.Kind.TIMEOUT,
                    spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e);
        } catch (IOException e) {
            throw new HttpException(HttpException.Kind.NETWORK,
                    spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new HttpException(HttpException.Kind.INVALID_REQUEST,
                    spec.getUrl(), spec.getMethod(), -1, 1, e.getMessage(), e);
        }
    }

    /**
     * Header 合并：与 OkHttpExecutor.mergeHeaders 完全一致，过滤 null。

     * 最后强制剔除 Accept-Encoding 与 Connection（大小写不敏感）：
     * - Accept-Encoding 一旦出现在请求头，HttpURLConnection 会关闭自动解压，
     *   body() 拿到的是压缩字节，Jsoup.parse 会得到乱码；
     * - Connection 属于 HttpURLConnection 的受限头，设置后会被静默忽略，
     *   不如直接剔除，交给底层自行管理。
     */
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

        // 压缩协商与连接管理交还 HttpURLConnection（大小写不敏感）
        removeHeaderIgnoreCase(out, "Accept-Encoding");
        removeHeaderIgnoreCase(out, "Connection");

        return out;
    }

    /** 大小写不敏感地移除指定 Header。HTTP 头名大小写不敏感，Map.remove(key) 会漏删 */
    private static void removeHeaderIgnoreCase(Map<String, String> map, String name) {
        map.keySet().removeIf(k -> k != null && k.equalsIgnoreCase(name));
    }
}