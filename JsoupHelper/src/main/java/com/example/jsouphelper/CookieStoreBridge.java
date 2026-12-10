package com.example.jsouphelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

/**
 * 类功能：Map<String,String> ↔ OkHttp CookieJar 桥接器。

 * 请求前把 Map 里的 name=value 注入 Cookie 头；
 * 响应后把 Set-Cookie 里的 name=value 回写进外部 Map。

 * 约束（重要）：
 * - 只有 name→value，无 domain / path / expires / secure / httpOnly
 * - 单站点抓取够用；多子域共享请业务层自己维护多个 map
 * - session cookie 与持久 cookie 一视同仁
 * - 外部传入不可变 Map 时，回写被安全忽略（只读模式）
 */
public class CookieStoreBridge implements CookieJar {

    private final Map<String, String> store;

    public CookieStoreBridge(Map<String, String> store) {
        this.store = store != null ? store : new LinkedHashMap<>();
    }

    @Override
    public List<Cookie> loadForRequest(HttpUrl url) {
        List<Cookie> list = new ArrayList<>(store.size());
        for (Map.Entry<String, String> e : store.entrySet()) {
            list.add(new Cookie.Builder()
                    .name(e.getKey())
                    .value(e.getValue())
                    .domain(url.host())
                    .path("/")
                    .build());
        }
        return list;
    }

    @Override
    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
        try {
            for (Cookie c : cookies) {
                store.put(c.name(), c.value());
            }
        } catch (UnsupportedOperationException ignored) {
            // 只读模式
        }
    }

    public Map<String, String> getStore() { return store; }
}