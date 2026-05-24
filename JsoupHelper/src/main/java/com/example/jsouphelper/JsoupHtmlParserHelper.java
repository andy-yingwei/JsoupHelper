package com.example.jsouphelper;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * HTML 解析辅助工具类（Optional 风格）

 * ===================================================================================
 * 设计说明（非常重要）
 * ===================================================================================
 * 1. 本类只负责 HTML 解析，不参与任何 HTTP 请求
 * 2. 所有“可能不存在结果”的方法均返回 Optional<T>
 * 3. 不再使用空字符串、null 或空集合作为“未找到”的返回值
 * 4. 默认值由调用方通过 Optional.orElse(...) 或 orElseGet(...) 决定

 * ===================================================================================
 * 与 Jsoup 版本关系
 * ===================================================================================
 * - 基准版本：org.jsoup:jsoup:1.22.1
 * - 仅使用以下 Jsoup API：
 *   Document / Element / Elements
 *   select / selectFirst / text / attr

 * ===================================================================================
 * 与 OkHttp 架构关系
 * ===================================================================================
 * - OkHttpDocumentFetcher 负责 HTTP
 * - 本类只接收 OkHttp 返回的 HTML 字符串解析结果

 * ===================================================================================
 *
 * @author 开发者
 * @version 2.0.0（Optional 风格）
 */
public final class JsoupHtmlParserHelper {

    private JsoupHtmlParserHelper() {}

    // ======================================== 文本提取（Optional） ========================================

    public static Optional<String> getFirstTextFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Element el = doc.selectFirst(cssQuery);
        return el != null ? Optional.of(el.text()) : Optional.empty();
    }

    public static String getFirstTextFromDocumentSafe(Document doc, String cssQuery, String defaultValue) {
        return getFirstTextFromDocumentOptional(doc, cssQuery).orElse(defaultValue);
    }

    public static Optional<String> getFirstTextFromElementOptional(Element element, String cssQuery) {
        if (element == null) return Optional.empty();
        Element el = element.selectFirst(cssQuery);
        return el != null ? Optional.of(el.text()) : Optional.empty();
    }

    public static String getFirstTextFromElementSafe(Element element, String cssQuery, String defaultValue) {
        return getFirstTextFromElementOptional(element, cssQuery).orElse(defaultValue);
    }

    public static Optional<String> getLastTextFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()).text());
    }

    public static String getLastTextFromDocumentSafe(Document doc, String cssQuery, String defaultValue) {
        return getLastTextFromDocumentOptional(doc, cssQuery).orElse(defaultValue);
    }

    public static Optional<String> getLastTextFromElementOptional(Element element, String cssQuery) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()).text());
    }

    public static String getLastTextFromElementSafe(Element element, String cssQuery, String defaultValue) {
        return getLastTextFromElementOptional(element, cssQuery).orElse(defaultValue);
    }

    public static Optional<String> getTextAtFromDocumentOptional(Document doc, String cssQuery, int index) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index).text())
                : Optional.empty();
    }

    public static String getTextAtFromDocumentSafe(Document doc, String cssQuery, int index, String defaultValue) {
        return getTextAtFromDocumentOptional(doc, cssQuery, index).orElse(defaultValue);
    }

    public static Optional<String> getTextAtFromElementOptional(Element element, String cssQuery, int index) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index).text())
                : Optional.empty();
    }

    public static String getTextAtFromElementSafe(Element element, String cssQuery, int index, String defaultValue) {
        return getTextAtFromElementOptional(element, cssQuery, index).orElse(defaultValue);
    }

    public static Optional<List<String>> getAllTextsFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        if (els.isEmpty()) return Optional.empty();

        List<String> list = new ArrayList<>();
        for (Element el : els) list.add(el.text());
        return Optional.of(list);
    }

    public static List<String> getAllTextsFromDocumentSafe(Document doc, String cssQuery, List<String> defaultList) {
        return getAllTextsFromDocumentOptional(doc, cssQuery).orElse(defaultList);
    }

    public static Optional<List<String>> getAllTextsFromElementOptional(Element element, String cssQuery) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        if (els.isEmpty()) return Optional.empty();

        List<String> list = new ArrayList<>();
        for (Element el : els) list.add(el.text());
        return Optional.of(list);
    }

    public static List<String> getAllTextsFromElementSafe(Element element, String cssQuery, List<String> defaultList) {
        return getAllTextsFromElementOptional(element, cssQuery).orElse(defaultList);
    }

    // ======================================== 属性提取（Optional） ========================================

    public static Optional<String> getFirstAttributeFromDocumentOptional(Document doc, String cssQuery, String attr) {
        if (doc == null) return Optional.empty();
        Element el = doc.selectFirst(cssQuery);
        return el != null ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    public static String getFirstAttributeFromDocumentSafe(Document doc, String cssQuery, String attr, String defaultValue) {
        return getFirstAttributeFromDocumentOptional(doc, cssQuery, attr).orElse(defaultValue);
    }

    public static Optional<String> getFirstAttributeFromElementOptional(Element element, String cssQuery, String attr) {
        if (element == null) return Optional.empty();
        Element el = element.selectFirst(cssQuery);
        return el != null ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    public static String getFirstAttributeFromElementSafe(Element element, String cssQuery, String attr, String defaultValue) {
        return getFirstAttributeFromElementOptional(element, cssQuery, attr).orElse(defaultValue);
    }

    public static Optional<String> getLastAttributeFromDocumentOptional(Document doc, String cssQuery, String attr) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()).attr(attr));
    }

    public static String getLastAttributeFromDocumentSafe(Document doc, String cssQuery, String attr, String defaultValue) {
        return getLastAttributeFromDocumentOptional(doc, cssQuery, attr).orElse(defaultValue);
    }

    public static Optional<String> getLastAttributeFromElementOptional(Element element, String cssQuery, String attr) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()).attr(attr));
    }

    public static String getLastAttributeFromElementSafe(Element element, String cssQuery, String attr, String defaultValue) {
        return getLastAttributeFromElementOptional(element, cssQuery, attr).orElse(defaultValue);
    }

    public static Optional<String> getAttributeAtFromDocumentOptional(Document doc, String cssQuery, String attr, int index) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index).attr(attr))
                : Optional.empty();
    }

    public static String getAttributeAtFromDocumentSafe(Document doc, String cssQuery, String attr, int index, String defaultValue) {
        return getAttributeAtFromDocumentOptional(doc, cssQuery, attr, index).orElse(defaultValue);
    }

    public static Optional<String> getAttributeAtFromElementOptional(Element element, String cssQuery, String attr, int index) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index).attr(attr))
                : Optional.empty();
    }

    public static String getAttributeAtFromElementSafe(Element element, String cssQuery, String attr, int index, String defaultValue) {
        return getAttributeAtFromElementOptional(element, cssQuery, attr, index).orElse(defaultValue);
    }

    public static Optional<List<String>> getAllAttributesFromDocumentOptional(Document doc, String cssQuery, String attr) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        if (els.isEmpty()) return Optional.empty();

        List<String> list = new ArrayList<>();
        for (Element el : els) list.add(el.attr(attr));
        return Optional.of(list);
    }

    public static List<String> getAllAttributesFromDocumentSafe(Document doc, String cssQuery, String attr, List<String> defaultList) {
        return getAllAttributesFromDocumentOptional(doc, cssQuery, attr).orElse(defaultList);
    }

    public static Optional<List<String>> getAllAttributesFromElementOptional(Element element, String cssQuery, String attr) {
        if (element == null) return Optional.empty();
        Elements els = element.select(cssQuery);
        if (els.isEmpty()) return Optional.empty();

        List<String> list = new ArrayList<>();
        for (Element el : els) list.add(el.attr(attr));
        return Optional.of(list);
    }

    public static List<String> getAllAttributesFromElementSafe(Element element, String cssQuery, String attr, List<String> defaultList) {
        return getAllAttributesFromElementOptional(element, cssQuery, attr).orElse(defaultList);
    }

    // ======================================== 元素提取（Optional） ========================================

    public static Optional<Element> getFirstElementFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Element el = doc.selectFirst(cssQuery);
        return el != null ? Optional.of(el) : Optional.empty();
    }

    public static Element getFirstElementFromDocumentSafe(Document doc, String cssQuery) {
        return getFirstElementFromDocumentOptional(doc, cssQuery).orElse(null);
    }

    public static Optional<Element> getFirstElementFromElementOptional(Element parent, String cssQuery) {
        if (parent == null) return Optional.empty();
        Element el = parent.selectFirst(cssQuery);
        return el != null ? Optional.of(el) : Optional.empty();
    }

    public static Element getFirstElementFromElementSafe(Element parent, String cssQuery) {
        return getFirstElementFromElementOptional(parent, cssQuery).orElse(null);
    }

    public static Optional<Element> getLastElementFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()));
    }

    public static Element getLastElementFromDocumentSafe(Document doc, String cssQuery) {
        return getLastElementFromDocumentOptional(doc, cssQuery).orElse(null);
    }

    public static Optional<Element> getLastElementFromElementOptional(Element parent, String cssQuery) {
        if (parent == null) return Optional.empty();
        Elements els = parent.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()));
    }

    public static Element getLastElementFromElementSafe(Element parent, String cssQuery) {
        return getLastElementFromElementOptional(parent, cssQuery).orElse(null);
    }

    public static Optional<Element> getElementAtFromDocumentOptional(Document doc, String cssQuery, int index) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index))
                : Optional.empty();
    }

    public static Element getElementAtFromDocumentSafe(Document doc, String cssQuery, int index) {
        return getElementAtFromDocumentOptional(doc, cssQuery, index).orElse(null);
    }

    public static Optional<Element> getElementAtFromElementOptional(Element parent, String cssQuery, int index) {
        if (parent == null) return Optional.empty();
        Elements els = parent.select(cssQuery);
        return index >= 0 && index < els.size()
                ? Optional.of(els.get(index))
                : Optional.empty();
    }

    public static Element getElementAtFromElementSafe(Element parent, String cssQuery, int index) {
        return getElementAtFromElementOptional(parent, cssQuery, index).orElse(null);
    }

    public static Optional<Elements> getElementsFromDocumentOptional(Document doc, String cssQuery) {
        if (doc == null) return Optional.empty();
        Elements els = doc.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(els);
    }

    public static Elements getElementsFromDocumentSafe(Document doc, String cssQuery) {
        return getElementsFromDocumentOptional(doc, cssQuery).orElse(new Elements());
    }

    public static Optional<Elements> getElementsFromElementOptional(Element parent, String cssQuery) {
        if (parent == null) return Optional.empty();
        Elements els = parent.select(cssQuery);
        return els.isEmpty() ? Optional.empty() : Optional.of(els);
    }

    public static Elements getElementsFromElementSafe(Element parent, String cssQuery) {
        return getElementsFromElementOptional(parent, cssQuery).orElse(new Elements());
    }

    // ======================================== 工具方法 ========================================

    public static int getElementCountFromDocument(Document doc, String cssQuery) {
        if (doc == null) return 0;
        return doc.select(cssQuery).size();
    }

    public static int getElementCountFromElement(Element element, String cssQuery) {
        if (element == null) return 0;
        return element.select(cssQuery).size();
    }

    public static boolean hasElementFromDocument(Document doc, String cssQuery) {
        if (doc == null) return false;
        return doc.selectFirst(cssQuery) != null;
    }

    public static boolean hasElementFromElement(Element element, String cssQuery) {
        if (element == null) return false;
        return element.selectFirst(cssQuery) != null;
    }
}