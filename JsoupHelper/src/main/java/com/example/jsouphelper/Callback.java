package com.example.jsouphelper;

/**
 * 类功能：异步请求回调接口。

 * onSuccess / onFailure 都在回调线程执行（非主线程），
 * 业务层若需更新 UI，请自行切换到主线程。

 * 注意（重要）：
 * 本接口的 onFailure 参数故意写成全限定名 com.example.jsouphelper.HttpException，
 * 目的是防止 IDE 自动补全时错选 android.net.http.HttpException（Android SDK 33 引入的同名类）。
 * 请勿改回短名，否则在某些 IDE 上会再次出现类型不兼容错误。
 */
public interface Callback {
    void onSuccess(HttpResult result);
    void onFailure(com.example.jsouphelper.HttpException error);
}