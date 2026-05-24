package com.example.jsouphelper;

import java.util.Map;

/**
 * 校验工具类（Validator / Guard）

 * ===========================================================================
 * 核心职责说明
 * ===========================================================================
 * 1) 校验 URL 是否合法
 * 2) 校验字符串是否为空
 * 3) 拦截非法或不安全的输入

 * ===========================================================================
 * 设计目标
 * ===========================================================================
 * - 尽早失败（Fail Fast）
 * - 统一校验规则
 * - 不依赖任何第三方库

 * ===========================================================================
 * 使用方式
 * ===========================================================================
 * ValidationUtils.validateUrl(url);

 * if (!ValidationUtils.isEmpty(text)) {
 *     // 使用 text
 * }

 * ===========================================================================
 *
 * @author 开发者
 * @version 2.0.0
 */
public final class ValidationUtils {

    /** 私有构造函数（工具类） */
    private ValidationUtils() {}

    // ======================= URL 校验 =======================

    /**
     * 校验 URL 是否合法
     *
     * @param url 待校验的 URL
     * @throws IllegalArgumentException 非法 URL
     */
    public static void validateUrl(String url) {
        if (isEmpty(url)) {
            throw new IllegalArgumentException("URL 不能为空");
        }

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalArgumentException(
                    "URL 必须是 http 或 https 协议：" + url
            );
        }
    }

    // ======================= 字符串校验 =======================

    /**
     * 判断字符串是否为空
     *
     * @param text 字符串
     * @return 是否为空
     */
    public static boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }

    /**
     * 判断字符串是否非空
     *
     * @param text 字符串
     * @return 是否非空
     */
    public static boolean isNotEmpty(String text) {
        return !isEmpty(text);
    }

    // ======================= Map 校验 =======================

    /**
     * 判断 Map 是否为空
     *
     * @param map Map
     * @return 是否为空
     */
    public static boolean isEmpty(Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    /**
     * 判断 Map 是否非空
     *
     * @param map Map
     * @return 是否非空
     */
    public static boolean isNotEmpty(Map<?, ?> map) {
        return !isEmpty(map);
    }
}
