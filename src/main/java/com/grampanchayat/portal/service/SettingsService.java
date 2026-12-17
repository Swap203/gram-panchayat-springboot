package com.grampanchayat.portal.service;

import com.grampanchayat.portal.model.Setting;
import com.grampanchayat.portal.repo.SettingRepo;
import jakarta.annotation.PostConstruct;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Key/value site settings, cached in memory. Available in templates as ${@settings.get('key')}. */
@Service("settings")
public class SettingsService {
    private final SettingRepo repo;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SettingsService(SettingRepo repo) { this.repo = repo; }

    @PostConstruct
    public void reload() {
        cache.clear();
        repo.findAll().forEach(s -> { if (s.v != null) cache.put(s.k, s.v); });
    }

    public String get(String k) { return get(k, ""); }

    public String get(String k, String def) {
        String v = cache.get(k);
        return (v == null || v.isEmpty()) ? def : v;
    }

    public boolean on(String k) { return "1".equals(cache.get(k)); }

    /** Localized value: key_mr / key_en with fallback to the other language. */
    public String l(String k) {
        String lang = "en".equals(LocaleContextHolder.getLocale().getLanguage()) ? "en" : "mr";
        String v = get(k + "_" + lang);
        return v.isEmpty() ? get(k + "_" + ("mr".equals(lang) ? "en" : "mr")) : v;
    }

    public String in(String k, String lang) {
        String v = get(k + "_" + lang);
        return v.isEmpty() ? get(k + "_" + ("mr".equals(lang) ? "en" : "mr")) : v;
    }

    public void save(String k, String v) {
        repo.save(new Setting(k, v == null ? "" : v));
        cache.put(k, v == null ? "" : v);
    }

    public void saveIfAbsent(String k, String v) {
        if (!repo.existsById(k)) save(k, v);
    }
}
