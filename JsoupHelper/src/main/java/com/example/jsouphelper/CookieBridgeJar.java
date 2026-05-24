package com.example.jsouphelper;

import android.util.Log;

import androidx.annotation.NonNull;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

/**
 * Cookie 桥接器（业务层 cookieMap ↔ OkHttp CookieJar）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 将业务层传入的 cookieMap 同步给 OkHttp
 * 2) 将服务器下发的 Set-Cookie 自动写回业务层 cookieMap
 * 3) 支持跨请求共享 Cookie
 * 4) 支持多域名 Cookie 隔离

 * ===========================================================================
 * 设计约束（非常重要）
 * ===========================================================================
 * - 不依赖 Jsoup 的任何 Cookie 能力
 * - 不直接暴露 OkHttp Cookie 内部结构给业务层
 * - 所有 Cookie 修改都发生在 HTTP 请求周期内

 * ===========================================================================
 * 使用方式（业务层无感知）
 * ===========================================================================
 * Map<String, String> cookieMap = new HashMap<>();

 * JsoupDocumentHelper.request(url)
 *         .withCookies(cookieMap)
 *         .get();

 * // 请求完成后，cookieMap 会自动包含服务端下发的新 Cookie

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public class CookieBridgeJar implements CookieJar {

    private static final String TAG = "CookieBridgeJar";

    /** 业务层传入的 cookieMap（可为 null） */
    private final Map<String, String> cookieMap;

    /** OkHttp 内部 Cookie 管理 */
    private final CookieManager cookieManager;

    /**
     * 构造函数
     *
     * @param cookieMap 业务层 cookieMap（可为 null）
     */
    public CookieBridgeJar(Map<String, String> cookieMap) {
        this.cookieMap = cookieMap;

        // 使用 Java 标准 CookieManager（不依赖 Jsoup）
        this.cookieManager = new CookieManager(
                null,
                CookiePolicy.ACCEPT_ALL
        );
    }

    /**
     * OkHttp 读取 Cookie（请求前调用）
     * 逻辑：
     * 1) 优先使用业务层 cookieMap
     * 2) 其次使用 OkHttp 内部已保存的 Cookie
     */
    @NonNull
    @Override
    public List<Cookie> loadForRequest(@NonNull HttpUrl url) {
        List<Cookie> result = new ArrayList<>();

        try {
            URI uri = URI.create(url.toString());

            // 从业务层 cookieMap 同步
            if (cookieMap != null && !cookieMap.isEmpty()) {
                for (Map.Entry<String, String> entry : cookieMap.entrySet()) {
                    result.add(createOkHttpCookie(
                            url,
                            entry.getKey(),
                            entry.getValue()
                    ));
                }
            }

            // 从 CookieManager 读取
            CookieStore store = cookieManager.getCookieStore();
            List<HttpCookie> httpCookies = store.get(uri);

            for (HttpCookie c : httpCookies) {
                result.add(createOkHttpCookie(
                        url,
                        c.getName(),
                        c.getValue()
                ));
            }

        } catch (Exception e) {
            Log.e(TAG, "loadForRequest error", e);
        }

        return result;
    }

    /**
     * OkHttp 保存 Cookie（响应后调用）
     * 逻辑：
     * 1) 保存到 OkHttp 内部 CookieStore
     * 2) 写回到业务层 cookieMap
     */
    @Override
    public void saveFromResponse(@NonNull HttpUrl url, @NonNull List<Cookie> cookies) {
        try {
            URI uri = URI.create(url.toString());

            for (Cookie cookie : cookies) {
                HttpCookie httpCookie = new HttpCookie(
                        cookie.name(),
                        cookie.value()
                );

                httpCookie.setDomain(cookie.domain());
                httpCookie.setPath(cookie.path());
                httpCookie.setSecure(cookie.secure());
                httpCookie.setHttpOnly(cookie.httpOnly());

                if (cookie.expiresAt() > 0) {
                    httpCookie.setMaxAge(
                            (cookie.expiresAt() - System.currentTimeMillis()) / 1000
                    );
                }

                cookieManager.getCookieStore().add(uri, httpCookie);
            }

            // 写回业务层 cookieMap
            syncToCookieMap(uri);

        } catch (Exception e) {
            Log.e(TAG, "saveFromResponse error", e);
        }
    }

    /**
     * 将 CookieStore 中的 Cookie 同步回业务层 cookieMap
     */
    private void syncToCookieMap(URI uri) {
        if (cookieMap == null) {
            return;
        }

        try {
            CookieStore store = cookieManager.getCookieStore();
            List<HttpCookie> cookies = store.get(uri);

            for (HttpCookie c : cookies) {
                cookieMap.put(c.getName(), c.getValue());
            }

        } catch (Exception e) {
            Log.e(TAG, "syncToCookieMap error", e);
        }
    }

    /**
     * 创建 OkHttp Cookie 对象
     */
    private Cookie createOkHttpCookie(HttpUrl url, String name, String value) {
        return new Cookie.Builder()
                .name(name)
                .value(value)
                .domain(url.host())
                .path("/")
                .build();
    }
}
