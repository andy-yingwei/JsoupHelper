package com.example.jsouphelper;

/**
 * 类功能：响应接受判定回调。

 * 用途：在 RetryConfig 只看状态码/异常之外，补充"内容级"重试触发。
 * 典型场景：
 * - Cloudflare 拦截（200 + challenge 页）
 * - 反爬验证页（200 + "请验证你是人类"）
 * - 空数据页（200 + "无结果"）
 * - 登录失效（200 + 跳登录页）

 * 执行时机：
 * - 同步路径：withRetry 循环里，每次拿到 HttpResult 后调用
 * - 异步路径：成功回调前调用，拒绝则视同失败（触发 fallback 或 onFailure）
 * - 状态码级重试（由 RetryConfig 处理）优先；状态码非 2xx 且 RetryConfig 判定要重试时，不调用本回调

 * 约束（重要）：
 * - 可能被多次调用（每次重试一次），请保持无副作用
 * - 不要在本回调里做网络请求
 * - 不要修改 result 里的对象（只读判定）
 * - 抛出的异常会被视为"拒绝"并记录日志，不会中断重试流程
 */
public interface ResponseAcceptor {
    /** 返回 true 接受此响应；false 表示拒绝，触发重试（同步）或失败（异步） */
    boolean accept(HttpResult result);
}
