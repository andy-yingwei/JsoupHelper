package com.example.jsouphelper;

/**
 * 类功能：请求取消句柄。

 * 由 getAsync / postAsync 返回，业务层持有后可在 onDestroy 等场景主动取消。

 * 语义：
 * - cancel() 是幂等的，多次调用无副作用
 * - cancel 后不会再回调 onSuccess / onFailure
 * - OkHttp 路径：底层调用 Call.cancel()，真正中断网络 I/O
 * - Jsoup 路径：置取消标志位，在重试循环的关键节点检查；已发出的请求无法中断 TCP，但不会再回调
 */
public interface Cancelable {
    /** 取消请求（幂等） */
    void cancel();
    /** 是否已取消 */
    boolean isCanceled();
}
