package com.example.myjsouphelper;

import android.os.Bundle;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.jsouphelper.*;
import com.example.myjsouphelper.R;

import org.jsoup.nodes.Document;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


/**
 * 类功能：帮助类手工测试页。
 *
 * 顶部状态栏分两段：
 * - 全局配置：onCreate 时固定，反映 HttpDocumentHelper.getGlobalConfig()
 * - 本次请求：每次点按钮实时更新，反映"这一次请求"的目标后端 / UA / 超时 / 重试
 *
 * 8 个按钮覆盖：OkHttp 同步 / Jsoup 同步 / OkHttp 异步 / POST / Cookie+Header / 提取测试 / 失败测试 / 清空
 *
 * 关于"到底走了哪个后端"：
 * - 状态栏显示的是"请求前指定 / 全局默认"，仅作参考
 * - 真正确认请以日志中的「实际后端=OK_HTTP / JSOUP」为准，该字段来自 HttpResult.getBackend()，
 *   是 OkHttpExecutor / JsoupExecutor 在返回结果时写入的客观事实（含 fallback 后的真实路径）
 */
public class MainActivity extends AppCompatActivity {

    private static final String TEST_URL = "https://example.com";
    private static final String TEST_POST_URL = "https://httpbin.org/post";

    private final ExecutorService io = Executors.newCachedThreadPool();

    private TextView tvStatus;
    private TextView tvLog;
    private ScrollView svLog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // ============ 1. 初始化全局配置 ============
        HttpDocumentHelper.setGlobalConfig(
                new GlobalConfig.Builder()
                        .setBackend(HttpBackend.OK_HTTP)
                        .setFallbackToJsoup(true)
                        .setDebug(true)
                        .build()
        );

        // ============ 2. 绑定视图 ============
        tvStatus = findViewById(R.id.tv_status);
        tvLog = findViewById(R.id.tv_log);
        svLog = findViewById(R.id.sv_log);

        showGlobalConfig();

        // ============ 3. 绑定按钮 ============
        findViewById(R.id.btn_okhttp_sync).setOnClickListener(v -> testOkHttpSync());
        findViewById(R.id.btn_jsoup_sync).setOnClickListener(v -> testJsoupSync());
        findViewById(R.id.btn_okhttp_async).setOnClickListener(v -> testOkHttpAsync());
        findViewById(R.id.btn_post).setOnClickListener(v -> testPost());
        findViewById(R.id.btn_cookie_header).setOnClickListener(v -> testCookieHeader());
        findViewById(R.id.btn_extract).setOnClickListener(v -> testExtract());
        findViewById(R.id.btn_fail).setOnClickListener(v -> testFail());
        findViewById(R.id.btn_clear).setOnClickListener(v -> tvLog.setText(""));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    // ==========================================================
    // 状态栏：全局配置快照（onCreate 调用一次）
    // ==========================================================
    private void showGlobalConfig() {
        GlobalConfig gc = HttpDocumentHelper.getGlobalConfig();
        RetryConfig retry = gc.getDefaultRetryConfig();
        tvStatus.setText(
                "【全局配置】\n"
                        + "backend=" + gc.getBackend()
                        + " | fallbackToJsoup=" + gc.isFallbackToJsoup()
                        + " | debug=" + gc.isDebug() + "\n"
                        + "默认重试: max=" + retry.getMaxRetries()
                        + " delay=" + retry.getInitialDelayMs() + "ms"
                        + " mult=" + retry.getBackoffMultiplier() + "\n"
                        + "【本次请求】点按钮后刷新（真伪以日志「实际后端=…」为准）"
        );
    }

    /**
     * 状态栏：本次请求的目标配置。
     *
     * @param scene  场景名（如 "OkHttp 同步"）
     * @param forced 按钮指定的后端；null 或 AUTO 表示"对比/跟随全局"，状态栏只显示提示文案
     * @param rc     本次请求实际使用的 RequestConfig
     */
    private void updateStatus(String scene, HttpBackend forced, RequestConfig rc) {
        GlobalConfig gc = HttpDocumentHelper.getGlobalConfig();
        RetryConfig retry = gc.getDefaultRetryConfig();

        // 目标后端文案：forced 为具体值时显示该值；null/AUTO 时显示"对比/跟随全局"
        String targetBackend;
        if (forced == null || forced == HttpBackend.AUTO) {
            HttpBackend globalEff = gc.getBackend() == HttpBackend.AUTO
                    ? HttpBackend.OK_HTTP : gc.getBackend();
            targetBackend = "对比/跟随全局（全局=" + globalEff + "，逐次结果见日志）";
        } else {
            targetBackend = forced.toString();
        }

        String ua = FingerprintHelper.resolveUserAgent(rc);

        String text =
                "【全局配置】\n"
                        + "backend=" + gc.getBackend()
                        + " | fallbackToJsoup=" + gc.isFallbackToJsoup()
                        + " | debug=" + gc.isDebug() + "\n"
                        + "【本次请求】" + scene + "\n"
                        + "目标后端=" + targetBackend
                        + " | 指纹=" + rc.isEnableFingerprint()
                        + " | 设备=" + rc.getDeviceType() + "\n"
                        + "UA=" + shorten(ua, 48) + "\n"
                        + "connectTimeout=" + rc.getConnectTimeoutMs() + "ms"
                        + " readTimeout=" + rc.getReadTimeoutMs() + "ms\n"
                        + "重试: max=" + retry.getMaxRetries()
                        + " delay=" + retry.getInitialDelayMs() + "ms"
                        + " mult=" + retry.getBackoffMultiplier();
        runOnUiThread(() -> tvStatus.setText(text));
    }

    // ==========================================================
    // 测试 1：OkHttp 同步 GET
    // ==========================================================
    private void testOkHttpSync() {
        final String tag = "OKHTTP-SYNC";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("OkHttp 同步 GET", HttpBackend.OK_HTTP, rc);

        io.execute(() -> {
            log(tag, "开始 GET " + TEST_URL);
            long t0 = System.currentTimeMillis();
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_URL)
                        .config(rc)
                        .useOkHttp()
                        .getResult();
                long cost = System.currentTimeMillis() - t0;
                log(tag, "成功 实际后端=" + r.getBackend()
                        + " status=" + r.getStatusCode()
                        + " cost=" + cost + "ms bodyLen=" + r.getRawHtml().length());
                log(tag, "title=" + HtmlExtractor.textFirst(r.getDocument(), "title", "(无 title)"));
            } catch (IllegalArgumentException e) {
                log(tag, "URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                logHttpException(tag, e);
            }
        });
    }

    // ==========================================================
    // 测试 2：原生 Jsoup 同步 GET
    // ==========================================================
    private void testJsoupSync() {
        final String tag = "JSOUP-SYNC";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("Jsoup 同步 GET", HttpBackend.JSOUP, rc);

        io.execute(() -> {
            log(tag, "开始 GET " + TEST_URL);
            long t0 = System.currentTimeMillis();
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_URL)
                        .config(rc)
                        .useJsoup()
                        .getResult();
                long cost = System.currentTimeMillis() - t0;
                log(tag, "成功 实际后端=" + r.getBackend()
                        + " status=" + r.getStatusCode()
                        + " cost=" + cost + "ms bodyLen=" + r.getRawHtml().length());
                log(tag, "title=" + HtmlExtractor.textFirst(r.getDocument(), "title", "(无 title)"));
            } catch (IllegalArgumentException e) {
                log(tag, "URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                logHttpException(tag, e);
            }
        });
    }

    // ==========================================================
    // 测试 3：OkHttp 异步 GET
    // ==========================================================
    private void testOkHttpAsync() {
        final String tag = "OKHTTP-ASYNC";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("OkHttp 异步 GET", HttpBackend.OK_HTTP, rc);

        log(tag, "开始异步 GET " + TEST_URL);
        long t0 = System.currentTimeMillis();
        try {
            HttpDocumentHelper.request(TEST_URL)
                    .config(rc)
                    .useOkHttp()
                    .getAsync(new Callback() {
                        @Override
                        public void onSuccess(HttpResult result) {
                            long cost = System.currentTimeMillis() - t0;
                            log(tag, "回调成功 实际后端=" + result.getBackend()
                                    + " status=" + result.getStatusCode()
                                    + " cost=" + cost + "ms");
                            log(tag, "title=" + HtmlExtractor.textFirst(result.getDocument(), "title", "(无 title)"));
                        }
                        @Override
                        public void onFailure(com.example.jsouphelper.HttpException error) {
                            logHttpException(tag, error);
                        }
                    });
        } catch (IllegalArgumentException e) {
            log(tag, "URL 非法: " + e.getMessage());
        }
    }

    // ==========================================================
    // 测试 4：POST 表单
    // ==========================================================
    private void testPost() {
        final String tag = "POST";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("OkHttp POST 表单", HttpBackend.OK_HTTP, rc);

        io.execute(() -> {
            Map<String, String> form = new LinkedHashMap<>();
            form.put("name", "测试 用户");
            form.put("value", "a&b=c");   // 故意带 & 和 =
            log(tag, "POST " + TEST_POST_URL + " form=" + form);

            long t0 = System.currentTimeMillis();
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_POST_URL)
                        .config(rc)
                        .useOkHttp()
                        .withData(form)
                        .postResult();
                long cost = System.currentTimeMillis() - t0;
                log(tag, "成功 实际后端=" + r.getBackend()
                        + " status=" + r.getStatusCode()
                        + " cost=" + cost + "ms");
                log(tag, "响应前 300 字: " + shorten(r.getRawHtml(), 300));
            } catch (IllegalArgumentException e) {
                log(tag, "URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                logHttpException(tag, e);
            }
        });
    }

    // ==========================================================
    // 测试 5：Cookie + Header（OkHttp vs Jsoup 对比）
    // 日志中的「实际后端=」来自 HttpResult.getBackend()，是客观事实，不是硬编码标签
    // ==========================================================
    private void testCookieHeader() {
        final String tag = "COOKIE+HEADER";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        // 传 AUTO 让状态栏显示"对比/跟随全局"，不再误导成"实际后端=OK_HTTP"
        updateStatus("Cookie+Header（OkHttp vs Jsoup 对比）", HttpBackend.AUTO, rc);

        io.execute(() -> {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Referer", "https://example.com/from");
            headers.put("X-Custom-Test", "yes");

            Map<String, String> cookiesOk = new LinkedHashMap<>();
            cookiesOk.put("test_cookie", "abc123");
            cookiesOk.put("session_id", "s-001");

            Map<String, String> cookiesJs = new LinkedHashMap<>();
            cookiesJs.put("test_cookie", "abc123");
            cookiesJs.put("session_id", "s-001");

            // ---------- 第 1 次：useOkHttp ----------
            log(tag, "发起 #1 useOkHttp()  cookies=" + cookiesOk + " headers=" + headers);
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_URL)
                        .config(rc)
                        .useOkHttp()
                        .withCookies(cookiesOk)
                        .withHeaders(headers)
                        .getResult();
                log(tag, "#1 实际后端=" + r.getBackend()
                        + " status=" + r.getStatusCode());
                log(tag, "#1 请求后 cookieMap=" + cookiesOk);
            } catch (IllegalArgumentException e) {
                log(tag, "#1 URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                log(tag, "#1 失败 kind=" + e.getKind()
                        + " status=" + e.getStatusCode() + " msg=" + e.getMessage());
            }

            // ---------- 第 2 次：useJsoup ----------
            log(tag, "发起 #2 useJsoup()   cookies=" + cookiesJs + " headers=" + headers);
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_URL)
                        .config(rc)
                        .useJsoup()
                        .withCookies(cookiesJs)
                        .withHeaders(headers)
                        .getResult();
                log(tag, "#2 实际后端=" + r.getBackend()
                        + " status=" + r.getStatusCode());
                log(tag, "#2 请求后 cookieMap=" + cookiesJs);
            } catch (IllegalArgumentException e) {
                log(tag, "#2 URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                log(tag, "#2 失败 kind=" + e.getKind()
                        + " status=" + e.getStatusCode() + " msg=" + e.getMessage());
            }

            log(tag, "对比结束  cookieOk=" + cookiesOk + "  cookieJs=" + cookiesJs);
        });
    }

    // ==========================================================
    // 测试 6：HtmlExtractor
    // ==========================================================
    private void testExtract() {
        final String tag = "EXTRACT";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("HtmlExtractor 提取", HttpBackend.OK_HTTP, rc);

        io.execute(() -> {
            log(tag, "请求 " + TEST_URL + " 并调用 HtmlExtractor 各种方法");
            try {
                HttpResult r = HttpDocumentHelper.request(TEST_URL).config(rc).getResult();
                Document doc = r.getDocument();
                log(tag, "实际后端=" + r.getBackend() + " status=" + r.getStatusCode());

                log(tag, "textFirst(title)     = " + HtmlExtractor.textFirst(doc, "title", "(无)"));
                log(tag, "textFirst(h1)        = " + HtmlExtractor.textFirst(doc, "h1", "(无)"));
                log(tag, "textNormFirst(h1)    = " + HtmlExtractor.textNormFirst(doc, "h1").orElse("(无)"));
                log(tag, "textClean(前 100 字) = " + shorten(HtmlExtractor.textClean(doc), 100));
                log(tag, "metaContent(description) = " + HtmlExtractor.metaContent(doc, "description").orElse("(无)"));
                log(tag, "absUrlList(a[href])  = " + HtmlExtractor.absUrlList(doc, "a[href]", "href"));
                log(tag, "attrFirst(p,class)   = " + HtmlExtractor.attrFirst(doc, "p", "class", "(无)"));
                log(tag, "count(p)             = " + HtmlExtractor.count(doc, "p"));
                log(tag, "exists(h1)           = " + HtmlExtractor.exists(doc, "h1"));
                log(tag, "htmlFirst(h1)        = " + HtmlExtractor.htmlFirst(doc, "h1").orElse("(无)"));
                log(tag, "outerHtmlFirst(h1)   = " + HtmlExtractor.outerHtmlFirst(doc, "h1").orElse("(无)"));
            } catch (IllegalArgumentException e) {
                log(tag, "URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                logHttpException(tag, e);
            }
        });
    }

    // ==========================================================
    // 测试 7：故意失败
    // ==========================================================
    private void testFail() {
        final String tag = "FAIL";
        RequestConfig rc = ConfigFactory.createDesktopRequestConfig();
        updateStatus("故意失败（不存在的域名）", HttpBackend.OK_HTTP, rc);

        io.execute(() -> {
            String badUrl = "https://nonexistent-domain-xyz-12345.com";
            log(tag, "请求不存在的域名 " + badUrl);
            long t0 = System.currentTimeMillis();
            try {
                HttpDocumentHelper.request(badUrl).config(rc).get();
                log(tag, "意外成功（不应该发生）");
            } catch (IllegalArgumentException e) {
                log(tag, "URL 非法: " + e.getMessage());
            } catch (com.example.jsouphelper.HttpException e) {
                log(tag, "预期失败 cost=" + (System.currentTimeMillis() - t0) + "ms");
                logHttpException(tag, e);
            }
        });
    }

    // ==========================================================
    // 工具
    // ==========================================================

    /** 统一打印 HttpException 的排查字段 */
    private void logHttpException(String tag, com.example.jsouphelper.HttpException e) {
        log(tag, "失败 kind=" + e.getKind()
                + " status=" + e.getStatusCode()
                + " attempt=" + e.getAttempt());
        log(tag, "  msg=" + e.getMessage());
    }

    private void log(String tag, String msg) {
        String time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        String line = "[" + time + "] [" + tag + "] " + msg + "\n";
        android.util.Log.d("MainActivity", "[" + tag + "] " + msg);
        runOnUiThread(() -> {
            tvLog.append(line);
            svLog.post(() -> svLog.fullScroll(View.FOCUS_DOWN));
        });
    }

    private static String shorten(String s, int n) {
        if (s == null) return "";
        String oneLine = s.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= n ? oneLine : oneLine.substring(0, n) + "...";
    }
}