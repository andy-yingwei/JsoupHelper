package com.example.jsouphelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 类功能：设备指纹 + UA 解析器。

 * 负责：
 * 1) 根据设备类型生成伪装浏览器的 Header（DESKTOP / MOBILE）
 * 2) 按优先级解析最终 User-Agent（用户设置 > API 库标识 > 指纹池 > 库标识）
 * 3) 维护桌面 / 移动 UA 池
 */
public final class FingerprintHelper {

    private static final Random RANDOM = new Random();

    /**
     * 库标识 UA。用于"不伪装浏览器"的场景：
     * 1) deviceType == API
     * 2) enableFingerprint == false 且用户未设 UA
     * 3) deviceType == null 极端兜底
     */
    public static final String LIB_UA = "JsoupHelper/2.0 (Android)";

    private static final Set<String> ALLOWED_HEADERS = new HashSet<>();
    static {
        ALLOWED_HEADERS.add("User-Agent");
        ALLOWED_HEADERS.add("Accept");
        ALLOWED_HEADERS.add("Accept-Language");
        ALLOWED_HEADERS.add("Accept-Encoding");
        ALLOWED_HEADERS.add("Cache-Control");
        ALLOWED_HEADERS.add("Connection");
        ALLOWED_HEADERS.add("Upgrade-Insecure-Requests");
    }

    private FingerprintHelper() {}

    /**
     * 解析最终 User-Agent。两个 Executor 都调用这一处，保证 UA 逻辑完全一致。
     * 优先级：用户设置 > API 用 LIB_UA > 指纹池随机 > LIB_UA
     */
    public static String resolveUserAgent(RequestConfig rc) {
        if (rc == null) return LIB_UA;

        String ua = rc.getUserAgent();
        if (ua != null && !ua.isEmpty()) return ua;

        if (rc.getDeviceType() == RequestConfig.DeviceType.API) return LIB_UA;

        if (rc.isEnableFingerprint()) {
            return getUserAgent(rc.getDeviceType(), LIB_UA);
        }
        return LIB_UA;
    }

    /** 根据设备类型从对应 UA 池随机取一个；API / null 返回 defaultAgent */
    public static String getUserAgent(
            RequestConfig.DeviceType deviceType,
            String defaultAgent
    ) {
        if (deviceType == null) return defaultAgent;

        switch (deviceType) {
            case MOBILE:
                return MOBILE_USER_AGENTS[RANDOM.nextInt(MOBILE_USER_AGENTS.length)];
            case API:
                return defaultAgent;
            case DESKTOP:
            default:
                return DESKTOP_USER_AGENTS[RANDOM.nextInt(DESKTOP_USER_AGENTS.length)];
        }
    }

    /** 生成设备指纹 Header；API 返回空 map（API 不伪装浏览器） */
    public static Map<String, String> generateFingerprintHeaders(
            RequestConfig.DeviceType deviceType
    ) {
        Map<String, String> headers = new HashMap<>();
        if (deviceType == null) return headers;

        switch (deviceType) {
            case DESKTOP:
                headers.put("Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8");
                headers.put("Accept-Language", "zh-CN,zh;q=0.9");
                headers.put("Accept-Encoding", "gzip, deflate, br");
                headers.put("Cache-Control", "max-age=0");
                headers.put("Connection", "keep-alive");
                break;

            case MOBILE:
                headers.put("Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
                headers.put("Accept-Language", "zh-CN,zh;q=0.9");
                headers.put("Accept-Encoding", "gzip, deflate");
                headers.put("Cache-Control", "no-cache");
                break;

            case API:
            default:
                // API 不伪装浏览器，保持空
                break;
        }
        return headers;
    }

    /**
     * 把指纹 Header 应用到目标 Map。
     * 业务优先：target 中已存在的 Header 不覆盖，只写白名单内的 Header。
     */
    public static void applyHeaders(
            Map<String, String> target,
            Map<String, String> headers
    ) {
        if (target == null || headers == null) return;

        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (!ALLOWED_HEADERS.contains(entry.getKey())) continue;
            if (target.containsKey(entry.getKey())) continue;
            target.put(entry.getKey(), entry.getValue());
        }
    }

    private static final String[] DESKTOP_USER_AGENTS = {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:124.0) "
                    + "Gecko/20100101 Firefox/124.0",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_3) AppleWebKit/605.1.15 "
                    + "(KHTML, like Gecko) Version/17.2 Safari/605.1.15"
    };

    private static final String[] MOBILE_USER_AGENTS = {
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_3 like Mac OS X) "
                    + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1",
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
    };
}