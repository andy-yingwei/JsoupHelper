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
 * - 带 defaultValue 的重载：找不到返回 defaultValue，不返回 null

 * attr 系列特殊处理：
 * - 属性不存在 → Optional.empty()
 * - 属性存在但值为空 → Optional.of("")

 * 安全保证：所有方法在 root == null 时安全返回 empty / 空 List / false / 0。

 * 注意（含自身 vs 不含自身）：
 * - exists(root, css) 只在 root 的【后代】中查，【不含 root 自身】
 * - selfMatches(el, css) 判断 el 【自身】是否匹配 css
 * - existsOrSelf(root, css) 两者都查，最稳

 * ================================================================
 * 方法速查表（★ 标记为本次新增）
 * ================================================================

 * 【文本提取】
 *   textFirst(root, css)              → Optional<String>  第一个匹配元素的文本
 *   textFirst(root, css, def)         → String            第一个匹配元素的文本，无则返回默认值
 *   textLast(root, css)               → Optional<String>  最后一个匹配元素的文本
 *   textLast(root, css, def)          → String            同上，无则返回默认值★
 *   textAt(root, css, i)              → Optional<String>  第 i 个（0 开始）匹配元素的文本
 *   textAt(root, css, i, def)         → String            同上，越界返回默认值★
 *   textList(root, css)               → List<String>      所有匹配元素的文本
 *   textJoined(root, css, sep)        → String            所有文本用 sep 拼接
 *   textNormFirst(root, css)          → Optional<String>  第一个文本（空白归一化）
 *   textNormFirst(root, css, def)     → String            同上，无则返回默认值★
 *   textNormList(root, css)           → List<String>      所有文本（每项空白归一化）★
 *   textOwnFirst(root, css)           → Optional<String>  第一个元素的"自身文本"（不含子元素文本）★
 *   textOwnFirst(root, css, def)      → String            同上，无则返回默认值★
 *   textOwnList(root, css)            → List<String>      所有元素的"自身文本"★
 *   textNonEmptyList(root, css)       → List<String>      所有非空文本（跳过空白项）★
 *   textClean(el)                     → String            干净可读文本（去 script/style/noscript）

 * 【属性提取】
 *   attrFirst(root, css, attr)        → Optional<String>  第一个匹配元素的 attr 值
 *   attrFirst(root, css, attr, def)   → String            同上，无则返回默认值
 *   attrLast(root, css, attr)         → Optional<String>  最后一个匹配元素的 attr 值
 *   attrLast(root, css, attr, def)    → String            同上，无则返回默认值★
 *   attrAt(root, css, attr, i)        → Optional<String>  第 i 个匹配元素的 attr 值
 *   attrAt(root, css, attr, i, def)   → String            同上，越界返回默认值★
 *   attrList(root, css, attr)         → List<String>      所有匹配元素的 attr 值（含空串）
 *   attrNonEmptyList(root, css, attr) → List<String>      所有非空 attr 值（跳过空串）★
 *   absUrlFirst(root, css, attr)      → Optional<String>  第一个匹配元素的 attr 绝对 URL
 *   absUrlFirst(root, css, attr, def) → String            同上，无则返回默认值★
 *   absUrlList(root, css, attr)       → List<String>      所有匹配元素的 attr 绝对 URL

 * 【元素提取】
 *   elementFirst(root, css)           → Optional<Element> 第一个匹配的元素
 *   elementFirst(root, css, def)      → Element           同上，无则返回默认值
 *   elementLast(root, css)            → Optional<Element> 最后一个匹配的元素
 *   elementLast(root, css, def)       → Element           同上，无则返回默认值★
 *   elementAt(root, css, i)           → Optional<Element> 第 i 个匹配的元素
 *   elementAt(root, css, i, def)      → Element           同上，无则返回默认值★
 *   elements(root, css)               → List<Element>     所有匹配的元素
 *   elements(root, css, def)          → Elements          同上，root 为 null 时返回默认值★
 *   parent(el)                        → Optional<Element> 父节点
 *   parent(el, def)                   → Element           同上，无则返回默认值★
 *   nextSibling(el)                   → Optional<Element> 下一个同级元素
 *   nextSibling(el, def)              → Element           同上，无则返回默认值★
 *   prevSibling(el)                   → Optional<Element> 上一个同级元素
 *   prevSibling(el, def)              → Element           同上，无则返回默认值★
 *   children(el)                      → List<Element>     直接子元素列表（不含更深后代）★
 *   children(el, def)                 → Elements          同上，el 为 null 时返回默认值★
 *   childAt(el, i)                    → Optional<Element> 第 i 个直接子元素★
 *   childAt(el, i, def)               → Elements          同上，越界返回默认值（单元素包装）★
 *   siblings(el)                      → List<Element>     所有同级元素（不含自身）★
 *   siblings(el, def)                 → Elements          同上，el 为 null 时返回默认值★
 *   indexOf(el)                       → int               el 在其父节点子元素中的索引（0 开始）★

 * 【存在性 / 判断】
 *   exists(root, css)                 → boolean          后代中是否有匹配元素（不含自身）
 *   existsOrSelf(root, css)           → boolean          自身或后代中是否有匹配元素★
 *   hasAttr(el, attr)                 → boolean          el 自身是否带 attr
 *   hasAttr(root, css, attr)          → boolean          第一个匹配元素自身是否带 attr
 *   hasChildren(el)                   → boolean          el 是否有元素子节点
 *   hasChild(el, css)                 → boolean          el 后代中是否有匹配元素（= exists）
 *   selfMatches(el, css)              → boolean          el 自身是否匹配 css
 *   count(root, css)                  → int              匹配元素个数（不含自身）

 * 【HTML】
 *   htmlFirst(root, css)              → Optional<String>  第一个匹配元素的 innerHTML
 *   htmlList(root, css)               → List<String>      所有匹配元素的 innerHTML
 *   outerHtmlFirst(root, css)         → Optional<String>  第一个匹配元素的 outerHTML
 *   outerHtmlList(root, css)          → List<String>      所有匹配元素的 outerHTML

 * 【meta / script】
 *   metaContent(root, nameOrProp)     → Optional<String>  meta 的 content（name 或 property）
 *   scriptContent(root, css)          → Optional<String>  script 正文（JSON-LD / 内联数据）

 * 【表格】
 *   tableRows(root, tableCss)         → List<Element>     表格所有 tr 行
 *   tableCells(root, tableCss, tdCss) → List<List<String>> 表格所有单元格文本，按行分组

 * 【表单】
 *   formValue(root, name)             → Optional<String>  按控件 name 取字段值

 * 【正则匹配】
 *   textMatchFirst(root, css, p)      → Optional<MatchResult> 第一个文本匹配
 *   textMatchList(root, css, p)       → List<MatchResult>      所有文本匹配
 *   attrMatchFirst(root, css, attr, p)→ Optional<MatchResult> 第一个 attr 匹配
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
        return els.isEmpty() ? Optional.empty() : Optional.of(Objects.requireNonNull(els.last()).text());
    }

    /** 取最后一个匹配元素的文本；没匹配返回 defaultValue */
    public static String textLast(Element root, String css, String defaultValue) {
        return textLast(root, css).orElse(defaultValue);
    }

    /** 取第 index 个（0 开始）匹配元素的文本；越界返回 empty */
    public static Optional<String> textAt(Element root, String css, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        return index < els.size() ? Optional.of(els.get(index).text()) : Optional.empty();
    }

    /** 取第 index 个（0 开始）匹配元素的文本；越界返回 defaultValue */
    public static String textAt(Element root, String css, int index, String defaultValue) {
        return textAt(root, css, index).orElse(defaultValue);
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

    /** 取第一个匹配元素的文本并做空白归一化；没匹配返回 defaultValue */
    public static String textNormFirst(Element root, String css, String defaultValue) {
        return textNormFirst(root, css).orElse(defaultValue);
    }

    /**
     * 取所有匹配元素的文本，每项都做空白归一化。
     * 适合抓列表页多条标题，一次拿到干净的字符串数组。
     */
    public static List<String> textNormList(Element root, String css) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) list.add(normalize(el.text()));
        return list;
    }

    /**
     * 取第一个匹配元素的"自身文本"（ownText）：只取该元素直接包含的文本，不含子元素文本。
     * 典型场景：<div>价格：<span>¥99</span></div> 取 div 得到 "价格："。
     */
    public static Optional<String> textOwnFirst(Element root, String css) {
        if (root == null) return Optional.empty();
        Element el = root.selectFirst(css);
        return el != null ? Optional.of(el.ownText()) : Optional.empty();
    }

    /** 取第一个匹配元素的"自身文本"；没匹配返回 defaultValue */
    public static String textOwnFirst(Element root, String css, String defaultValue) {
        return textOwnFirst(root, css).orElse(defaultValue);
    }

    /** 取所有匹配元素的"自身文本"列表（不含子元素文本） */
    public static List<String> textOwnList(Element root, String css) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) list.add(el.ownText());
        return list;
    }

    /**
     * 取所有匹配元素的非空文本（跳过纯空白项）。
     * 返回原始文本，不做归一化；需要归一化用 textNormList。
     */
    public static List<String> textNonEmptyList(Element root, String css) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) {
            String t = el.text();
            if (!t.trim().isEmpty()) list.add(t);
        }
        return list;
    }

    /**
     * 提取指定元素的"干净可读文本"：去掉 script / style / noscript 后归一化空白。

     * 传 Document 时清理整个 body（避免 <head> 的 title/meta 混进来）；
     * 传普通子元素时清理该元素自身（不会越权取整个 body）。
     */
    public static String textClean(Element root) {
        if (root == null) return "";
        Element target = root;
        if (root instanceof Document doc) {
            target = doc.body();
        }
        if (target == null) return "";
        Element clone = target.clone();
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
        Element el = Objects.requireNonNull(els.last());
        return el.hasAttr(attr) ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    /** 取最后一个匹配元素指定属性；没有匹配或属性不存在时返回 defaultValue */
    public static String attrLast(Element root, String css, String attr, String defaultValue) {
        return attrLast(root, css, attr).orElse(defaultValue);
    }

    /** 取第 index 个（0 开始）匹配元素指定属性的值 */
    public static Optional<String> attrAt(Element root, String css, String attr, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        if (index >= els.size()) return Optional.empty();
        Element el = els.get(index);
        return el.hasAttr(attr) ? Optional.of(el.attr(attr)) : Optional.empty();
    }

    /** 取第 index 个（0 开始）匹配元素指定属性；越界或属性不存在时返回 defaultValue */
    public static String attrAt(Element root, String css, String attr, int index, String defaultValue) {
        return attrAt(root, css, attr, index).orElse(defaultValue);
    }

    /** 取所有匹配元素指定属性的值（只收集属性存在的元素，可能含空串） */
    public static List<String> attrList(Element root, String css, String attr) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) if (el.hasAttr(attr)) list.add(el.attr(attr));
        return list;
    }

    /**
     * 取所有匹配元素指定属性的非空值（跳过属性不存在和属性值为空白）。
     * 适合抓 a[href] / img[src] 时过滤掉 href="" 这种占位。
     */
    public static List<String> attrNonEmptyList(Element root, String css, String attr) {
        if (root == null) return Collections.emptyList();
        Elements els = root.select(css);
        List<String> list = new ArrayList<>(els.size());
        for (Element el : els) {
            if (!el.hasAttr(attr)) continue;
            String v = el.attr(attr);
            if (!v.trim().isEmpty()) list.add(v);
        }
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

    /** 取第一个匹配元素指定属性的"绝对 URL"；没匹配或属性不存在时返回 defaultValue */
    public static String absUrlFirst(Element root, String css, String attr, String defaultValue) {
        return absUrlFirst(root, css, attr).orElse(defaultValue);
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
        return els.isEmpty() ? Optional.empty() : Optional.ofNullable(els.last());
    }

    /** 取最后一个匹配的元素对象；没匹配返回 defaultValue（可为 null） */
    public static Element elementLast(Element root, String css, Element defaultValue) {
        return elementLast(root, css).orElse(defaultValue);
    }

    /** 取第 index 个（0 开始）匹配的元素对象 */
    public static Optional<Element> elementAt(Element root, String css, int index) {
        if (root == null || index < 0) return Optional.empty();
        Elements els = root.select(css);
        return index < els.size() ? Optional.of(els.get(index)) : Optional.empty();
    }

    /** 取第 index 个（0 开始）匹配的元素对象；越界返回 defaultValue（可为 null） */
    public static Element elementAt(Element root, String css, int index, Element defaultValue) {
        return elementAt(root, css, index).orElse(defaultValue);
    }

    /** 取所有匹配的元素对象列表 */
    public static List<Element> elements(Element root, String css) {
        if (root == null) return Collections.emptyList();
        return new ArrayList<>(root.select(css));
    }

    /** 取所有匹配的元素对象（直接返回 Jsoup 的 Elements，方便链式 .first() / .select() 等）；root 为 null 时返回 defaultValue */
    public static Elements elements(Element root, String css, Elements defaultValue) {
        if (root == null) return defaultValue;
        return root.select(css);
    }

    /** 取指定元素的父节点 */
    public static Optional<Element> parent(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.parent());
    }

    /** 取指定元素的父节点；无则返回 defaultValue */
    public static Element parent(Element el, Element defaultValue) {
        return parent(el).orElse(defaultValue);
    }

    /** 取指定元素的下一个同级元素 */
    public static Optional<Element> nextSibling(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.nextElementSibling());
    }

    /** 取指定元素的下一个同级元素；无则返回 defaultValue */
    public static Element nextSibling(Element el, Element defaultValue) {
        return nextSibling(el).orElse(defaultValue);
    }

    /** 取指定元素的上一个同级元素 */
    public static Optional<Element> prevSibling(Element el) {
        if (el == null) return Optional.empty();
        return Optional.ofNullable(el.previousElementSibling());
    }

    /** 取指定元素的上一个同级元素；无则返回 defaultValue */
    public static Element prevSibling(Element el, Element defaultValue) {
        return prevSibling(el).orElse(defaultValue);
    }

    /** 取某元素的所有直接子元素（不递归更深后代） */
    public static List<Element> children(Element el) {
        if (el == null) return Collections.emptyList();
        return new ArrayList<>(el.children());
    }

    /** 取某元素的所有直接子元素（直接返回 Jsoup 的 Elements）；el 为 null 时返回 defaultValue */
    public static Elements children(Element el, Elements defaultValue) {
        if (el == null) return defaultValue;
        return el.children();
    }

    /** 取某元素的第 index 个（0 开始）直接子元素；越界返回 empty */
    public static Optional<Element> childAt(Element el, int index) {
        if (el == null || index < 0) return Optional.empty();
        Elements kids = el.children();
        return index < kids.size() ? Optional.of(kids.get(index)) : Optional.empty();
    }

    /**
     * 取某元素的第 index 个（0 开始）直接子元素，包装成单元素 Elements 返回。
     * 越界 / el 为 null / index < 0 时返回 defaultValue。
     */
    public static Elements childAt(Element el, int index, Elements defaultValue) {
        if (el == null || index < 0) return defaultValue;
        Elements kids = el.children();
        if (index >= kids.size()) return defaultValue;
        Elements single = new Elements(1);
        single.add(kids.get(index));
        return single;
    }

    /** 取某元素的所有同级元素（不含自身）；无同级时返回空 List */
    public static List<Element> siblings(Element el) {
        if (el == null) return Collections.emptyList();
        return new ArrayList<>(el.siblingElements());
    }

    /** 取某元素的所有同级元素（直接返回 Jsoup 的 Elements，不含自身）；el 为 null 时返回 defaultValue */
    public static Elements siblings(Element el, Elements defaultValue) {
        if (el == null) return defaultValue;
        return el.siblingElements();
    }

    /**
     * 取某元素在其父节点的所有子元素中的索引（0 开始）。
     * 无父节点或 el 为 null 时返回 -1。
     */
    public static int indexOf(Element el) {
        if (el == null || el.parent() == null) return -1;
        return el.elementSiblingIndex();
    }

    // ==================== 存在性 / 判断 ====================

    /**
     * 判断在 root 的【后代】中是否存在匹配 css 的元素。

     * 注意：本方法【不包含 root 自身】。
     * 例如 exists(doc.body(), "body") 返回 false（body 自己不是 body 的后代）。
     * 若需要"含自身"语义，用 existsOrSelf 或 selfMatches。
     */
    public static boolean exists(Element root, String css) {
        return root != null && root.selectFirst(css) != null;
    }

    /**
     * 判断 root 【自身或其后代】中是否存在匹配 css 的元素。
     * 等价于 selfMatches(root, css) || exists(root, css)。
     */
    public static boolean existsOrSelf(Element root, String css) {
        if (root == null) return false;
        return selfMatches(root, css) || exists(root, css);
    }

    /**
     * 判断某 element 自身是否带有指定属性（只看自身，不看后代）。
     * el 为 null 或 attr 为 null 时返回 false。
     */
    public static boolean hasAttr(Element el, String attr) {
        return el != null && attr != null && el.hasAttr(attr);
    }

    /**
     * 判断第一个匹配 css 的元素是否带有指定属性（只看该元素自身）。

     * 注意：找不到匹配元素时返回 false，与"元素存在但无此属性"返回值相同，
     * 无法区分两者；需要区分请自行用 elementFirst + hasAttr。
     */
    public static boolean hasAttr(Element root, String css, String attr) {
        if (root == null) return false;
        Element el = root.selectFirst(css);
        return el != null && el.hasAttr(attr);
    }

    /**
     * 判断某 element 是否存在任何子元素（只算元素节点，不算文本/注释节点）。
     * 例：<div>  </div>（只有空白文本）返回 false。
     */
    public static boolean hasChildren(Element el) {
        return el != null && el.childrenSize() > 0;
    }

    /**
     * 判断某 element 的后代中是否存在匹配 css 的子元素。
     * 与 exists(el, css) 完全等价，仅方法名语义更直白；不含 el 自身。
     */
    public static boolean hasChild(Element el, String css) {
        return exists(el, css);
    }

    /**
     * 判断某 element 【自身】是否匹配 css 选择器。
     * 与 exists 完全相反：exists 查后代，本方法查自己。
     * 例：el 是 <div class="product"> 时，selfMatches(el, ".product") 返回 true。
     */
    public static boolean selfMatches(Element el, String css) {
        return el != null && css != null && el.is(css);
    }

    /** 统计匹配元素个数（不含 root 自身） */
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

    /**
     * 按 meta 的 name 或 property 取 content（先 name 后 property）。
     * 用属性值精确比对，不拼 CSS 选择器字符串，name/property 含特殊字符也安全。
     */
    public static Optional<String> metaContent(Element root, String nameOrProperty) {
        if (root == null || nameOrProperty == null) return Optional.empty();
        Element byName = null;
        Element byProperty = null;
        for (Element meta : root.select("meta")) {
            if (byName == null && meta.hasAttr("name")
                    && nameOrProperty.equals(meta.attr("name"))) {
                byName = meta;
            }
            if (byProperty == null && meta.hasAttr("property")
                    && nameOrProperty.equals(meta.attr("property"))) {
                byProperty = meta;
            }
            if (byName != null && byProperty != null) break;
        }
        Element el = byName != null ? byName : byProperty;
        return (el != null && el.hasAttr("content"))
                ? Optional.of(el.attr("content")) : Optional.empty();
    }

    /** 取指定 script 标签的正文（data），用于 JSON-LD / 内联初始化数据 */
    public static Optional<String> scriptContent(Element root, String css) {
        return elementFirst(root, css).map(Element::data);
    }

    // ==================== 表格 ====================

    /** 取指定表格的所有 tr 行 */
    public static List<Element> tableRows(Element root, String tableCss) {
        Optional<Element> table = elementFirst(root, tableCss);
        if (table.isEmpty()) return Collections.emptyList();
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

    /**
     * 按控件 name 取表单字段值（支持 input[value] / textarea 正文 / select 选中项）。
     * 用属性值精确比对，不拼 CSS 选择器字符串，name 含 "[]" 等特殊字符也安全。
     */
    public static Optional<String> formValue(Element root, String name) {
        if (root == null || name == null) return Optional.empty();
        Element el = root.getElementsByAttributeValue("name", name).first();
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
