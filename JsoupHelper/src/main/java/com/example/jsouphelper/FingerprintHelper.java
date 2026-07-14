package com.example.jsouphelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 设备指纹助手类（Header / UA 生成器）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 根据设备类型生成合理的 User-Agent
 * 2) 生成配套的 HTTP Header（伪装成真实浏览器）
 * 3) 支持桌面 / 移动 / API 三种指纹策略

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 降低被目标站识别为爬虫的概率
 * - 与具体 HTTP 实现解耦
 * - 可被 OkHttp / Jsoup 共用
 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * Map<String, String> headers =
 *         FingerprintHelper.generateFingerprintHeaders(DeviceType.MOBILE);

 * RequestConfig config = new RequestConfig.Builder()
 *         .setEnableFingerprint(true)
 *         .setCustomHeaders(headers)
 *         .build();
 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public final class FingerprintHelper {

    private static final Random RANDOM = new Random();

    /** 允许的请求头白名单 */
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

    /** 私有构造函数（工具类） */
    private FingerprintHelper() {}

    // ======================= User-Agent =======================

    /**
     * 根据设备类型获取 User-Agent
     *
     * @param deviceType 设备类型
     * @param defaultAgent 默认 UA
     * @return 生成的 User-Agent
     */
    public static String getUserAgent(
            RequestConfig.DeviceType deviceType,
            String defaultAgent
    ) {
        if (deviceType == null) {
            return defaultAgent;
        }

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

    // ======================= 指纹 Header =======================

    /**
     * 生成设备指纹 Header
     *
     * @param deviceType 设备类型
     * @return Header Map
     */
    public static Map<String, String> generateFingerprintHeaders(
            RequestConfig.DeviceType deviceType
    ) {
        Map<String, String> headers = new HashMap<>();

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
                headers.put("Accept", "application/json, text/plain, */*");
                headers.put("Accept-Language", "zh-CN,zh;q=0.9");
                headers.put("Accept-Encoding", "gzip, deflate, br");
                headers.put("Cache-Control", "no-cache");
                break;
        }

        return headers;
    }

    /**
     * 应用 Header 到请求中
     *
     * 【核心变更】
     * - 采用「业务 Header 优先」策略
     * - 若 target 中已存在同名 Header，则不再覆盖
     * - 仅对 ALLOWED_HEADERS 白名单内的 Header 生效
     *
     * 设计原因：
     * - 避免指纹 Helper 静默覆盖业务层手动设置的 UA / Accept / Referer 等
     * - 对反爬严格的站点（如 ph132.cc）尤为重要
     *
     * @param target 目标 Header Map
     * @param headers 要应用的 Header
     */
    public static void applyHeaders(
            Map<String, String> target,
            Map<String, String> headers
    ) {
        if (target == null || headers == null) {
            return;
        }

        for (Map.Entry<String, String> entry : headers.entrySet()) {
            // 仅处理白名单 Header
            if (!ALLOWED_HEADERS.contains(entry.getKey())) {
                continue;
            }

            // ✅ 业务层已设置该 Header，则不再覆盖（业务优先）
            if (target.containsKey(entry.getKey())) {
                continue;
            }

            target.put(entry.getKey(), entry.getValue());
        }
    }

    // ======================= 内置 UA 池 =======================

    /** 桌面 UA 池 */
    private static final String[] DESKTOP_USER_AGENTS = {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:124.0) "
                    + "Gecko/20100101 Firefox/124.0",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_3) AppleWebKit/605.1.15 "
                    + "(KHTML, like Gecko) Version/17.2 Safari/605.1.15"
    };

    /** 移动 UA 池 */
    private static final String[] MOBILE_USER_AGENTS = {
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_3 like Mac OS X) "
                    + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Mobile/15E148 Safari/604.1",
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
    };
}
