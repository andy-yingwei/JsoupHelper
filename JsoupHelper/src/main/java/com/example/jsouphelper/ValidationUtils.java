package com.example.jsouphelper;

import java.util.Map;

/**
 * 类功能：参数校验工具类。
 */
public final class ValidationUtils {

    private ValidationUtils() {}

    /** 校验 URL 必须以 http:// 或 https:// 开头 */
    public static void validateUrl(String url) {
        if (isEmpty(url)) throw new IllegalArgumentException("URL 不能为空");
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalArgumentException("URL 必须是 http 或 https 协议：" + url);
        }
    }

    /** 字符串是否为空（null 或全空白） */
    public static boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }

    /** 字符串是否非空 */
    public static boolean isNotEmpty(String text) { return !isEmpty(text); }

    /** Map 是否为空 */
    public static boolean isEmpty(Map<?, ?> map) { return map == null || map.isEmpty(); }

    /** Map 是否非空 */
    public static boolean isNotEmpty(Map<?, ?> map) { return !isEmpty(map); }
}
