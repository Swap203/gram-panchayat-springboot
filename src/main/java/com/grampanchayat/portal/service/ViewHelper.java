package com.grampanchayat.portal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.grampanchayat.portal.model.DocumentType;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.Temporal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bilingual & formatting helpers for templates: ${@tt.t('English','मराठी')}, ${@tt.f(post,'title')} … */
@Component("tt")
public class ViewHelper {
    private static final String[] MONTHS_MR = {"जानेवारी", "फेब्रुवारी", "मार्च", "एप्रिल", "मे", "जून", "जुलै", "ऑगस्ट", "सप्टेंबर", "ऑक्टोबर", "नोव्हेंबर", "डिसेंबर"};
    private static final String[] MONTHS_EN = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    private static final Pattern YT = Pattern.compile("(?:youtu\\.be/|youtube\\.com/(?:watch\\?v=|embed/|shorts/))([\\w-]{11})");
    private static final Safelist SAFE = Safelist.relaxed()
            .addAttributes(":all", "class")
            .addTags("hr", "figure", "figcaption")
            .preserveRelativeLinks(true);

    private final MessageSource messages;
    private final ObjectMapper json;

    public ViewHelper(MessageSource messages, ObjectMapper json) { this.messages = messages; this.json = json; }

    public String lang() { return "en".equals(LocaleContextHolder.getLocale().getLanguage()) ? "en" : "mr"; }
    public boolean mr() { return "mr".equals(lang()); }
    public String other() { return mr() ? "en" : "mr"; }

    /** Inline bilingual text (mainly admin panel). */
    public String t(String en, String mr) { return mr() ? mr : en; }

    public String msg(String key, Object... args) {
        return messages.getMessage(key, args.length == 0 ? null : args, key, LocaleContextHolder.getLocale());
    }

    /** Localized entity field: f(post, "title") reads titleMr / titleEn with fallback. */
    public String f(Object obj, String field) {
        if (obj == null) return "";
        var acc = PropertyAccessorFactory.forDirectFieldAccess(obj);
        String a = str(acc.getPropertyValue(field + (mr() ? "Mr" : "En")));
        return !a.isEmpty() ? a : str(acc.getPropertyValue(field + (mr() ? "En" : "Mr")));
    }

    public String cat(String list, String key) {
        if (key == null) return "";
        String[] v = Catalog.ALL.getOrDefault(list, Map.of()).get(key);
        return v == null ? key : (mr() ? v[1] : v[0]);
    }
    public Map<String, String> options(String list) {
        Map<String, String> o = new LinkedHashMap<>();
        Catalog.ALL.getOrDefault(list, Map.of()).forEach((k, v) -> o.put(k, mr() ? v[1] : v[0]));
        return o;
    }
    public String pair(String[] p) { return p == null ? "" : (mr() ? p[1] : p[0]); }

    public String month(int m) { return mr() ? MONTHS_MR[m - 1] : MONTHS_EN[m - 1]; }
    public String mon(int m) { String s = month(m); return s.length() > 3 ? s.substring(0, 3) : s; }

    public String date(Temporal d) {
        if (d == null) return "";
        LocalDate ld = d instanceof LocalDateTime ldt ? ldt.toLocalDate() : (LocalDate) d;
        return ld.getDayOfMonth() + " " + month(ld.getMonthValue()) + " " + ld.getYear();
    }
    public String dateTime(LocalDateTime d) {
        return d == null ? "" : date(d) + ", " + d.format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH));
    }
    public String dmy(Temporal d) {
        if (d == null) return "";
        LocalDate ld = d instanceof LocalDateTime ldt ? ldt.toLocalDate() : (LocalDate) d;
        return ld.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public String excerpt(String s, int n) {
        if (s == null) return "";
        String t = Jsoup.parse(s).text().replaceAll("\\s+", " ").trim();
        return t.length() > n ? t.substring(0, n) + "…" : t;
    }

    /** Sanitised HTML for admin-authored rich text. Plain text gets line breaks. */
    public String rich(String s) {
        if (s == null || s.isBlank()) return "";
        if (s.matches("(?s).*<(p|br|ul|ol|h\\d|strong|table|div)\\b.*")) return clean(s);
        return HtmlUtils.htmlEscape(s).replace("\n", "<br>");
    }
    public String nl(String s) { return s == null ? "" : HtmlUtils.htmlEscape(s).replace("\n", "<br>"); }

    public static String clean(String html) { return html == null ? null : Jsoup.clean(html, SAFE); }

    public String youtube(String url) {
        if (url == null) return null;
        Matcher m = YT.matcher(url);
        return m.find() ? "https://www.youtube-nocookie.com/embed/" + m.group(1) : null;
    }

    public List<String> lines(String s) {
        if (s == null) return List.of();
        return Arrays.stream(s.split("\\r?\\n")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    public String status(String s) { return s == null ? "" : msg("st_" + s.toLowerCase()); }
    public String badge(String s) {
        return switch (s == null ? "" : s) {
            case "APPROVED", "DOCUMENT_GENERATED", "READY_FOR_COLLECTION" -> "ok";
            case "UNDER_VERIFICATION", "PENDING_DOCUMENTS" -> "warn";
            case "REJECTED" -> "bad";
            default -> "info";
        };
    }
    public String role(String r) {
        return switch (r == null ? "" : r) {
            case "admin" -> t("Administrator", "प्रशासक");
            case "officer" -> t("Approving Officer", "मंजूरी अधिकारी");
            default -> t("Operator / Clerk", "ऑपरेटर / लिपिक");
        };
    }

    public List<Map<String, Object>> extraFields(DocumentType dt) {
        if (dt == null || dt.extraFields == null || dt.extraFields.isBlank()) return List.of();
        try { return json.readValue(dt.extraFields, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }
    public Map<String, String> extraData(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try { return json.readValue(raw, new TypeReference<LinkedHashMap<String, String>>() {}); } catch (Exception e) { return Map.of(); }
    }
    public String fieldLabel(Map<String, Object> fd) {
        Object v = mr() ? fd.getOrDefault("mr", fd.get("en")) : fd.get("en");
        return v == null ? "" : v.toString();
    }

    public String icon(String code) {
        return switch (code == null ? "" : code) {
            case "birth" -> "👶"; case "death" -> "🕊️"; case "marriage" -> "💍"; case "gavthan" -> "🏘️"; case "dongari" -> "⛰️";
            case "residence" -> "🏠"; case "noc" -> "✅"; case "housetax" -> "🧾"; case "propertytax" -> "💰"; case "construction" -> "🏗️";
            case "water" -> "🚰"; case "assessment" -> "📋"; case "character" -> "🎖️"; default -> "📄";
        };
    }

    /** Rebuilds a query string with one parameter replaced: qs("a=1&page=2", "page", 3) -> "?a=1&page=3". */
    public String qs(String query, String key, Object value) {
        StringBuilder sb = new StringBuilder();
        if (query != null && !query.isBlank()) {
            for (String part : query.split("&")) {
                if (part.isEmpty() || part.startsWith(key + "=") || part.equals(key)) continue;
                sb.append(sb.length() == 0 ? "" : "&").append(part);
            }
        }
        if (value != null) sb.append(sb.length() == 0 ? "" : "&").append(key).append("=").append(java.net.URLEncoder.encode(value.toString(), java.nio.charset.StandardCharsets.UTF_8));
        return "?" + sb;
    }

    public java.util.List<Integer> range(int from, int to) {
        java.util.List<Integer> r = new java.util.ArrayList<>();
        for (int i = from; i <= to; i++) r.add(i);
        return r;
    }

    public java.util.List<com.grampanchayat.portal.model.Post> byCategory(java.util.List<com.grampanchayat.portal.model.Post> list, String cat) {
        return list == null ? java.util.List.of() : list.stream().filter(p -> cat.equals(p.category)).toList();
    }

    public String titles(java.util.List<com.grampanchayat.portal.model.Post> list) {
        return list == null ? "" : String.join(", ", list.stream().map(p -> f(p, "title")).toList());
    }

    public String colLabel(ContentRegistry.Def d, String col) {
        if ("createdAt".equals(col)) return t("Created", "तयार");
        if ("type".equals(col)) return t("Type", "प्रकार");
        for (ContentRegistry.Field f : d.fields()) if (f.name().equals(col)) return f.label(mr());
        return col;
    }

    public int sum(java.util.Collection<Integer> values) { return values == null ? 0 : values.stream().mapToInt(Integer::intValue).sum(); }

    public String certLang(String l) {
        return "mr".equals(l) ? "मराठी" : "en".equals(l) ? "English" : t("Marathi + English", "मराठी + इंग्रजी");
    }

    public String initial(String s) { return s == null || s.isBlank() ? "?" : new String(Character.toChars(s.trim().codePointAt(0))); }

    private static String str(Object o) { return o == null ? "" : o.toString(); }
}
