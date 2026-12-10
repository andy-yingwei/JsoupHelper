package com.example.jsouphelper;

/**
 * 类功能：HTTP 后端类型枚举。

 * AUTO    = 跟随 GlobalConfig（默认 OK_HTTP）
 * OK_HTTP = 强制 OkHttp
 * JSOUP   = 强制原生 Jsoup
 */
public enum HttpBackend {
    AUTO, OK_HTTP, JSOUP
}
