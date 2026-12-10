package com.example.jsouphelper;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 类功能：HTML 数据提取工具类。

 * 用法统一以 Element 为根（Document 继承自 Element，可直接传入）。

 * 返回值语义：
 * - Optional<T> 表示"可能不存在"：找不到返回 Optional.empty()
 * - List<T>     表示"所有匹配项"：找不到返回空 List（不是 null）

 * attr 系列特殊处理：
 * - 属性不存在 → Optional.empty()
 * - 属性存在但值为空 → Optional.of("")

 * 安全保证：所有方法在 root == null 时安全返回 empty / 空 List / false / 0。
 */
public final class HtmlExtractor {

    private HtmlExtractor() {}

    // ==================== 文本提取 ====================

    /** 取第一个匹配元素的文本；没匹配返回 empty */
    public static Optional<String> textFirst(Element root, String css) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst(css);
        return el != null ? Optional.of(el.text()) : Optional.empty();
    }

    /** 取第一个匹配元素的文本；没匹配返回 defaultValue */
    public static String textFirst(Element root, String css, String defaultValue) {
        return textFirst(root, css).orElse(defaultValue);
    }

    /** 取最后一个匹配元素的文本 */
    public static Optional<String> textLast(Element root, String css) {
        if (root == null) return Optional.empty();
        Elements els = root.select(css);
        return els.isEmpty() ? Optional.empty() : Optional.of(els.last().text());
    }

    /** 取第 index 个（0 开始）匹配元素的文本；越界返回 empty */
    public static Optional<String> textAt(Element root, String css, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        return index < els.size() ? Optional.of(els.get(index).text()) : Optional.empty();
    }

    /** 取所有匹配元素的文本列表（无匹配返回空 List） */
    public static List<String> textList(Element root, String css) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) list.add(el.text());
        return list;
    }

    /** 取所有匹配元素的文本，用 sep 拼成一个字符串 */
    public static String textJoined(Element root, String css, String sep) {
        return String.join(sep, textList(root, css));
    }

    /** 取第一个匹配元素的文本并做空白归一化（连续空白折叠成一个空格，首尾 trim） */
    public static Optional<String> textNormFirst(Element root, String css) {
        return textFirst(root, css).map(HtmlExtractor::normalize);
    }

    /** 提取页面的"干净可读文本"：去掉 script / style / noscript 后归一化空白 */
    public static String textClean(Element root) {
        if (root == null) return "";
        Document doc = root.ownerDocument();
        Element body = (doc != null && doc.body() != null) ? doc.body() : root;
        Element clone = body.clone();
        clone.select("script, style, noscript").remove();
        return normalize(clone.text());
    }

    // ==================== 属性提取 ====================

    /** 取第一个匹配元素指定属性的值；属性不存在返回 empty，属性存在但为空返回 of("") */
    public static Optional<String> attrFirst(Element root, String css, String attr) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst(css);
        return (el != null && el.hasAttr(attr)) ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    /** 取第一个匹配元素指定属性；没有匹配或属性不存在时返回 defaultValue */
    public static String attrFirst(Element root, String css, String attr, String defaultValue) {
        return attrFirst(root, css, attr).orElse(defaultValue);
    }

    /** 取最后一个匹配元素指定属性的值 */
    public static Optional<String> attrLast(Element root, String css, String attr) {
        if (root == null) return Optional.empty();
        Elements els = root.select(css);
        if (els.isEmpty()) return Optional.empty();
        Element el = els.last();
        return el.hasAttr(attr) ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    /** 取第 index 个（0 开始）匹配元素指定属性的值 */
    public static Optional<String> attrAt(Element root, String css, String attr, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        if (index >= els.size()) return Optional.empty();
        Element el = els.get(index);
        return el.hasAttr(attr) ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    /** 取所有匹配元素指定属性的值（只收集属性存在的元素） */
    public static List<String> attrList(Element root, String css, String attr) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) if (el.hasAttr(attr)) list.add(el.attr(attr));
        return list;
    }

    /** 取第一个匹配元素指定属性的"绝对 URL"（相对链接自动拼成完整地址） */
    public static Optional<String> absUrlFirst(Element root, String css, String attr) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst(css);
        if (el == null || !el.hasAttr(attr)) return Optional.empty();
        String abs = el.absUrl(attr);
        return Optional.of(abs.isEmpty() ? el.attr(attr) : abs);
    }

    /** 取所有匹配元素指定属性的绝对 URL 列表 */
    public static List<String> absUrlList(Element root, String css, String attr) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) {
            if (!el.hasAttr(attr)) continue;
            String abs = el.absUrl(attr);
            list.add(abs.isEmpty() ? el.attr(attr) : abs);
        }
        return list;
    }

    // ==================== 元素提取 ====================

    /** 取第一个匹配的元素对象 */
    public static Optional<Element> elementFirst(Element root, String css) {
        if (root == null) return Optional.empty();
        return Optional.ofNullable(root.selectFirst(css));
    }

    /** 取第一个匹配的元素对象；没匹配返回 defaultValue（可为 null） */
    public static Element elementFirst(Element root, String css, Element defaultValue) {
        return elementFirst(root, css).orElse(defaultValue);
    }

    /** 取最后一个匹配的元素对象 */
    public static Optional<Element> elementLast(Element root, String css) {
        if (root == null) return Optional.empty();
        Elements els = root.select(css);
        return els.isEmpty() ? Optional.empty() : Optional.of(els.last());
    }

    /** 取第 index 个（0 开始）匹配的元素对象 */
    public static Optional<Element> elementAt(Element root, String css, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        return index < els.size() ? Optional.of(els.get(index)) : Optional.empty();
    }

    /** 取所有匹配的元素对象列表 */
    public static List<Element> elements(Element root, String css) {
        if (root == null) return Collections.emptyList();
        return new ArrayList<>(root.select(css));
    }

    /** 取指定元素的父节点 */
    public static Optional<Element> parent(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.parent());
    }

    /** 取指定元素的下一个同级元素 */
    public static Optional<Element> nextSibling(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.nextElementSibling());
    }

    /** 取指定元素的上一个同级元素 */
    public static Optional<Element> prevSibling(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.previousElementSibling());
    }

    // ==================== 存在性 / 计数 ====================

    /** 判断是否存在匹配元素 */
    public static boolean exists(Element root, String css) {
        return root != null && root.selectFirst(css) != null;
    }

    /** 统计匹配元素个数 */
    public static int count(Element root, String css) {
        return root == null ? 0 : root.select(css).size();
    }

    // ==================== HTML ====================

    /** 取第一个匹配元素的内部 HTML（innerHTML） */
    public static Optional<String> htmlFirst(Element root, String css) {
        return elementFirst(root, css).map(Element::html);
    }

    /** 取所有匹配元素的内部 HTML 列表 */
    public static List<String> htmlList(Element root, String css) {
        List<String> list = new ArrayList<>();
        for (Element el : elements(root, css)) list.add(el.html());
        return list;
    }

    /** 取第一个匹配元素的外层 HTML（outerHTML，含自身标签） */
    public static Optional<String> outerHtmlFirst(Element root, String css) {
        return elementFirst(root, css).map(Element::outerHtml);
    }

    /** 取所有匹配元素的外层 HTML 列表 */
    public static List<String> outerHtmlList(Element root, String css) {
        List<String> list = new ArrayList<>();
        for (Element el : elements(root, css)) list.add(el.outerHtml());
        return list;
    }

    // ==================== meta / script ====================

    /** 按 meta 的 name 或 property 取 content（先 name 后 property） */
    public static Optional<String> metaContent(Element root, String nameOrProperty) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst("meta[name=" + nameOrProperty + "]");
        if (el == null) el = root.selectFirst("meta[property=" + nameOrProperty + "]");
        return (el != null && el.hasAttr("content")) ? Optional.of(el.attr("content")) : Optional.empty();
    }

    /** 取指定 script 标签的正文（data），用于 JSON-LD / 内联初始化数据 */
    public static Optional<String> scriptContent(Element root, String css) {
        return elementFirst(root, css).map(Element::data);
    }

    // ==================== 表格 ====================

    /** 取指定表格的所有 tr 行 */
    public static List<Element> tableRows(Element root, String tableCss) {
        Optional<Element> table = elementFirst(root, tableCss);
        if (!table.isPresent()) return Collections.emptyList();   // 【修复#2】避免 orElseGet 泛型推断失败
        return new ArrayList<>(table.get().select("tr"));
    }

    /** 取指定表格的所有单元格文本，按行分组（cellCss 通常为 "td" 或 "td, th"） */
    public static List<List<String>> tableCells(Element root, String tableCss, String cellCss) {
        List<List<String>> rows = new ArrayList<>();
        for (Element tr : tableRows(root, tableCss)) {
            List<String> cells = new ArrayList<>();
            for (Element td : tr.select(cellCss)) cells.add(normalize(td.text()));
            rows.add(cells);
        }
        return rows;
    }

    // ==================== 表单 ====================

    /** 按控件 name 取表单字段值（支持 input[value] / textarea 正文 / select 选中项） */
    public static Optional<String> formValue(Element root, String name) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst("[name=" + name + "]");
        if (el == null) return Optional.empty();
        String tag = el.tagName();
        if ("textarea".equalsIgnoreCase(tag)) return Optional.of(el.text());
        if ("select".equalsIgnoreCase(tag)) {
            Element opt = el.selectFirst("option[selected]");
            if (opt == null) opt = el.selectFirst("option");
            return opt != null ? Optional.of(opt.val()) : Optional.empty();
        }
        return el.hasAttr("value") ? Optional.of(el.attr("value")) : Optional.empty();
    }

    // ==================== 正则匹配 ====================

    /** 对第一个匹配元素的文本应用正则，返回第一个匹配结果 */
    public static Optional<MatchResult> textMatchFirst(Element root, String css, Pattern p) {
        return textFirst(root, css).map(t -> {
            Matcher m = p.matcher(t);
            return m.find() ? m.toMatchResult() : null;
        }).filter(Objects::nonNull);
    }

    /** 对所有匹配元素的文本应用正则，返回所有匹配结果 */
    public static List<MatchResult> textMatchList(Element root, String css, Pattern p) {
        List<MatchResult> out = new ArrayList<>();
        for (String t : textList(root, css)) {
            Matcher m = p.matcher(t);
            while (m.find()) out.add(m.toMatchResult());
        }
        return out;
    }

    /** 对第一个匹配元素的指定属性应用正则，返回第一个匹配结果（常用于从 onclick / href 里抠 ID） */
    public static Optional<MatchResult> attrMatchFirst(Element root, String css, String attr, Pattern p) {
        return attrFirst(root, css, attr).map(v -> {
            Matcher m = p.matcher(v);
            return m.find() ? m.toMatchResult() : null;
        }).filter(Objects::nonNull);
    }

    // ==================== 内部工具 ====================

    /** 归一化空白：连续空白折叠成一个空格，首尾 trim */
    private static String normalize(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", " ").trim();
    }
}
