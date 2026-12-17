package com.grampanchayat.portal.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;

/** Theme & layout chosen in Admin → Theme & Layout. Used in templates as ${@theme...}. */
@Service("theme")
public class ThemeService {

    public record Preset(String key, String en, String mr, String primary, String secondary, String accent) {}
    public record Font(String key, String name, String query) {}

    public static final List<Preset> PRESETS = List.of(
            new Preset("saffron", "Saffron & Green (Maharashtra)", "केशरी व हिरवा", "#d9560b", "#0f7b3d", "#f4b400"),
            new Preset("green", "Village Green", "गाव हिरवा", "#14804a", "#0b4f6c", "#e0a100"),
            new Preset("royal", "Royal Blue", "राजेशाही निळा", "#1d4ed8", "#0f766e", "#f59e0b"),
            new Preset("maroon", "Maroon Heritage", "मरून वारसा", "#8b1e3f", "#7a5c00", "#d4a017"),
            new Preset("teal", "Teal Modern", "टील आधुनिक", "#0f766e", "#334155", "#f97316"),
            new Preset("purple", "Purple Festive", "जांभळा उत्सव", "#6d28d9", "#be185d", "#f59e0b"),
            new Preset("earth", "Earth & Clay", "माती रंग", "#9a3412", "#365314", "#ca8a04"));

    public static final List<Font> FONTS = List.of(
            new Font("mukta", "Mukta", "Mukta:wght@400;600;700;800"),
            new Font("noto", "Noto Sans Devanagari", "Noto+Sans+Devanagari:wght@400;600;700;800"),
            new Font("baloo", "Baloo 2", "Baloo+2:wght@400;600;700;800"),
            new Font("hind", "Hind", "Hind:wght@400;600;700"),
            new Font("tiro", "Tiro Devanagari Marathi", "Tiro+Devanagari+Marathi"));

    /** id -> {English, Marathi} in default order. */
    public static final LinkedHashMap<String, String[]> SECTIONS = new LinkedHashMap<>();
    static {
        SECTIONS.put("hero", new String[]{"Hero banner / slider", "मुख्य बॅनर / स्लाइडर"});
        SECTIONS.put("ticker", new String[]{"Important notice ticker", "महत्त्वाच्या सूचना पट्टी"});
        SECTIONS.put("services", new String[]{"Online services", "ऑनलाइन सेवा"});
        SECTIONS.put("stats", new String[]{"Village at a glance (numbers)", "गाव एका नजरेत (आकडे)"});
        SECTIONS.put("about", new String[]{"About the village", "गावाविषयी"});
        SECTIONS.put("officials", new String[]{"Sarpanch & officials", "सरपंच व पदाधिकारी"});
        SECTIONS.put("notices", new String[]{"Notices & news", "सूचना व बातम्या"});
        SECTIONS.put("events", new String[]{"Upcoming events", "आगामी कार्यक्रम"});
        SECTIONS.put("birthdays", new String[]{"Birthday board", "वाढदिवस फलक"});
        SECTIONS.put("gallery", new String[]{"Photo gallery", "फोटो गॅलरी"});
        SECTIONS.put("schemes", new String[]{"Government schemes", "शासकीय योजना"});
        SECTIONS.put("development", new String[]{"Development works", "विकास कामे"});
        SECTIONS.put("ads", new String[]{"Advertisement board", "जाहिरात फलक"});
        SECTIONS.put("contact", new String[]{"Contact strip", "संपर्क पट्टी"});
    }

    private final SettingsService s;
    private final ObjectMapper json;

    public ThemeService(SettingsService s, ObjectMapper json) { this.s = s; this.json = json; }

    public List<Preset> getPresets() { return PRESETS; }
    public List<Font> getFonts() { return FONTS; }
    public Map<String, String[]> getSections() { return SECTIONS; }

    private Preset preset() {
        String k = s.get("theme_preset", "saffron");
        return PRESETS.stream().filter(p -> p.key().equals(k)).findFirst().orElse(PRESETS.get(0));
    }
    private static String hex(String v, String def) { return v != null && v.matches("^#[0-9a-fA-F]{6}$") ? v : def; }
    private String pick(String key, String def, String... allowed) {
        String v = s.get(key, def);
        return Arrays.asList(allowed).contains(v) ? v : def;
    }

    public String primary() { return hex(s.get("theme_primary"), preset().primary()); }
    public String secondary() { return hex(s.get("theme_secondary"), preset().secondary()); }
    public String accent() { return hex(s.get("theme_accent"), preset().accent()); }
    public Font font() {
        String k = s.get("theme_font", "mukta");
        return FONTS.stream().filter(f -> f.key().equals(k)).findFirst().orElse(FONTS.get(0));
    }
    public String header() { return pick("theme_header", "classic", "classic", "centered", "minimal"); }
    public String width() { return pick("layout_width", "full", "full", "boxed"); }
    public String cards() { return pick("card_style", "soft", "soft", "flat", "bordered"); }
    public String hero() { return pick("hero_style", "slider", "slider", "split", "compact"); }
    public String footer() { return pick("footer_style", "dark", "dark", "light"); }
    public int radius() {
        try { return Math.max(0, Math.min(28, Integer.parseInt(s.get("corner_radius", "14")))); } catch (NumberFormatException e) { return 14; }
    }

    public String cssVars() {
        return ":root{--p:" + primary() + ";--s:" + secondary() + ";--a:" + accent() + ";--r:" + radius() + "px;--font:'" + font().name() + "',system-ui,sans-serif}";
    }
    public String fontLink() { return "https://fonts.googleapis.com/css2?family=" + font().query() + "&display=swap"; }
    public String bodyClasses() {
        return "hdr-" + header() + " w-" + width() + " cards-" + cards() + " hero-" + hero() + ("dark".equals(footer()) ? " ft-dark" : " ft-light");
    }

    /** Ordered map of home section id -> enabled. */
    public LinkedHashMap<String, Boolean> homeSections() {
        LinkedHashMap<String, Boolean> out = new LinkedHashMap<>();
        try {
            String raw = s.get("home_sections");
            if (!raw.isBlank()) {
                List<Map<String, Object>> saved = json.readValue(raw, new TypeReference<>() {});
                for (Map<String, Object> m : saved) {
                    String id = String.valueOf(m.get("id"));
                    if (SECTIONS.containsKey(id)) { String on = String.valueOf(m.get("on")); out.put(id, !"0".equals(on) && !"false".equals(on)); }
                }
            }
        } catch (Exception ignored) { }
        for (String id : SECTIONS.keySet()) out.putIfAbsent(id, true);
        return out;
    }
}
