package com.grampanchayat.portal.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final ApplicationRepo apps;
    private final CertificateRepo certs;
    private final MessageRepo messages;
    private final DocumentTypeRepo docTypes;
    private final UserRepo users;
    private final SettingsService settings;
    private final ThemeService theme;
    private final StorageService storage;
    private final AuthService auth;
    private final PasswordEncoder encoder;
    private final ViewHelper tt;
    private final ObjectMapper json;
    private final SettingRepo settingRepo;
    private final PostRepo posts;
    private final MediaRepo media;
    private final MemberRepo members;
    private final BirthdayRepo birthdays;
    private final ApplicationFileRepo files;
    private final ApplicationHistoryRepo history;
    private final NotificationRepo notes;

    public AdminController(ApplicationRepo apps, CertificateRepo certs, MessageRepo messages, DocumentTypeRepo docTypes, UserRepo users,
                           SettingsService settings, ThemeService theme, StorageService storage, AuthService auth, PasswordEncoder encoder,
                           ViewHelper tt, ObjectMapper json, SettingRepo settingRepo, PostRepo posts, MediaRepo media, MemberRepo members,
                           BirthdayRepo birthdays, ApplicationFileRepo files, ApplicationHistoryRepo history, NotificationRepo notes) {
        this.apps = apps; this.certs = certs; this.messages = messages; this.docTypes = docTypes; this.users = users; this.settings = settings;
        this.theme = theme; this.storage = storage; this.auth = auth; this.encoder = encoder; this.tt = tt; this.json = json;
        this.settingRepo = settingRepo; this.posts = posts; this.media = media; this.members = members; this.birthdays = birthdays;
        this.files = files; this.history = history; this.notes = notes;
    }

    @GetMapping("/login")
    public String login() { return auth.current() != null ? "redirect:/admin" : "admin/login"; }

    // ------------------------------------------------------------------ dashboard

    @GetMapping
    public String dashboard(Model m) {
        List<String> pending = List.of("SUBMITTED", "UNDER_VERIFICATION", "PENDING_DOCUMENTS");
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("total", apps.count());
        stats.put("pending", apps.countByStatusIn(pending));
        stats.put("approved", apps.countByStatusIn(List.of("APPROVED", "DOCUMENT_GENERATED", "READY_FOR_COLLECTION")));
        stats.put("rejected", apps.countByStatusIn(List.of("REJECTED")));
        stats.put("generated", certs.countByRevokedFalse());
        stats.put("citizens", apps.countCitizens());
        stats.put("today", apps.countByCreatedAtAfter(LocalDate.now().atStartOfDay()));
        stats.put("messages", messages.countByStatus("NEW"));
        m.addAttribute("stats", stats);

        LinkedHashMap<LocalDate, Integer> trend = new LinkedHashMap<>();
        for (int i = 13; i >= 0; i--) trend.put(LocalDate.now().minusDays(i), 0);
        for (Application a : apps.findByCreatedAtAfter(LocalDate.now().minusDays(13).atStartOfDay()))
            trend.computeIfPresent(a.createdAt.toLocalDate(), (k, v) -> v + 1);
        m.addAttribute("trend", trend);
        m.addAttribute("trendMax", Math.max(1, trend.values().stream().mapToInt(Integer::intValue).max().orElse(1)));

        Map<Long, DocumentType> types = new HashMap<>();
        docTypes.findAll().forEach(d -> types.put(d.id, d));
        List<Object[]> byType = new ArrayList<>(apps.countByType());
        byType.sort((a, b) -> Long.compare((Long) b[1], (Long) a[1]));
        m.addAttribute("byType", byType.stream().limit(8).toList());
        m.addAttribute("byTypeMax", byType.isEmpty() ? 1L : Math.max(1L, (Long) byType.get(0)[1]));
        m.addAttribute("typeMap", types);
        m.addAttribute("recent", apps.findTop8ByOrderByIdDesc());
        return "admin/dashboard";
    }

    // ------------------------------------------------------------------ password

    @GetMapping("/password")
    public String password() { return "admin/password"; }

    @PostMapping("/password")
    public String passwordPost(@RequestParam("current_password") String current, @RequestParam("new_password") String nw,
                               @RequestParam("confirm_password") String confirm, RedirectAttributes ra) {
        User u = auth.current();
        if (!encoder.matches(current, u.passwordHash)) { Flash.err(ra, tt.t("Current password is wrong.", "सध्याचा पासवर्ड चुकीचा आहे.")); return "redirect:/admin/password"; }
        if (nw.length() < 8 || !nw.matches(".*\\d.*") || !nw.matches(".*[A-Za-z].*")) {
            Flash.err(ra, tt.t("New password must be at least 8 characters with letters and numbers.", "नवीन पासवर्ड किमान ८ अक्षरांचा, अक्षरे व अंक असलेला असावा."));
            return "redirect:/admin/password";
        }
        if (!nw.equals(confirm)) { Flash.err(ra, tt.t("Passwords do not match.", "पासवर्ड जुळत नाहीत.")); return "redirect:/admin/password"; }
        u.passwordHash = encoder.encode(nw);
        u.mustChangePassword = false;
        users.save(u);
        Flash.ok(ra, tt.t("Password changed.", "पासवर्ड बदलला."));
        return "redirect:/admin";
    }

    // ------------------------------------------------------------------ settings

    /** {key, en, mr, type, bilingual} */
    public static final List<String[]> SETTINGS = List.of(
            new String[]{"#", "Village information", "गावाची माहिती"},
            new String[]{"village_name", "Village name", "गावाचे नाव", "text", "1"},
            new String[]{"gp_name", "Gram Panchayat name", "ग्रामपंचायतीचे नाव", "text", "1"},
            new String[]{"gp_code", "Short code (used in application & certificate numbers)", "लघु कोड (अर्ज व दाखला क्रमांकासाठी)", "text", "0"},
            new String[]{"taluka", "Taluka", "तालुका", "text", "1"},
            new String[]{"district", "District", "जिल्हा", "text", "1"},
            new String[]{"pin", "PIN code", "पिन कोड", "text", "0"},
            new String[]{"population", "Population", "लोकसंख्या", "text", "0"},
            new String[]{"households", "Total households", "एकूण कुटुंबे", "text", "0"},
            new String[]{"area", "Area (e.g. 12.5 sq. km)", "क्षेत्रफळ (उदा. १२.५ चौ.कि.मी.)", "text", "0"},
            new String[]{"wards", "Number of wards", "प्रभागांची संख्या", "text", "0"},
            new String[]{"village_intro", "Short introduction (home page)", "थोडक्यात परिचय (मुख्यपृष्ठ)", "textarea", "1"},
            new String[]{"history", "Village history", "गावाचा इतिहास", "html", "1"},
            new String[]{"geography", "Geographical information", "भौगोलिक माहिती", "html", "1"},
            new String[]{"map_embed", "Google Maps embed URL (src of the embed code)", "Google Maps embed URL (embed कोडमधील src)", "text", "0"},
            new String[]{"village_map_image", "Village map / boundary image", "गावाचा नकाशा / हद्द प्रतिमा", "image", "0"},
            new String[]{"#", "Office & contact", "कार्यालय व संपर्क"},
            new String[]{"office_address", "Office address", "कार्यालयाचा पत्ता", "textarea", "1"},
            new String[]{"office_phone", "Office phone", "कार्यालय फोन", "text", "0"},
            new String[]{"office_email", "Official e-mail", "अधिकृत ई-मेल", "text", "0"},
            new String[]{"office_hours", "Office working hours", "कार्यालयीन वेळ", "text", "1"},
            new String[]{"important_contacts", "Important contact numbers (one per line: Name - Number)", "महत्त्वाचे संपर्क (प्रत्येक ओळीत: नाव - क्रमांक)", "textarea", "1"},
            new String[]{"logo", "Gram Panchayat logo", "ग्रामपंचायत लोगो", "image", "0"},
            new String[]{"office_photo", "Office photograph", "कार्यालयाचा फोटो", "image", "0"},
            new String[]{"facebook", "Facebook URL", "Facebook URL", "text", "0"},
            new String[]{"youtube", "YouTube URL", "YouTube URL", "text", "0"},
            new String[]{"whatsapp", "WhatsApp number", "WhatsApp क्रमांक", "text", "0"},
            new String[]{"#", "Certificates & services", "दाखले व सेवा"},
            new String[]{"cert_number_format", "Certificate number format ({GP} {CODE} {YEAR} {SEQ})", "दाखला क्रमांक नमुना ({GP} {CODE} {YEAR} {SEQ})", "text", "0"},
            new String[]{"signatory", "Signatory designation printed on certificates", "दाखल्यावरील स्वाक्षरी करणाऱ्याचे पद", "text", "1"},
            new String[]{"cert_footer", "Footer note on certificates", "दाखल्याच्या तळटीप", "text", "1"},
            new String[]{"citizen_download", "Allow citizens to download generated certificates online (only if legally permitted)", "तयार दाखले नागरिकांना ऑनलाइन डाउनलोड करू द्या (कायद्याने परवानगी असल्यासच)", "checkbox", "0"},
            new String[]{"show_qr", "Print QR verification code on certificates", "दाखल्यावर QR पडताळणी कोड छापा", "checkbox", "0"});

    @GetMapping("/settings")
    public String settingsPage(Model m) { m.addAttribute("schema", SETTINGS); return "admin/settings"; }

    @PostMapping("/settings")
    public String settingsSave(MultipartHttpServletRequest req, RedirectAttributes ra) {
        for (String[] f : SETTINGS) {
            if (f[0].equals("#")) continue;
            String key = f[0], type = f[3];
            boolean bi = "1".equals(f[4]);
            switch (type) {
                case "image" -> {
                    try {
                        MultipartFile mf = req.getFile(key);
                        StorageService.Stored s = storage.storePublic(mf, StorageService.IMAGES, "site", null);
                        if (s != null) { storage.deletePublic(settings.get(key)); settings.save(key, s.path()); }
                        else if (req.getParameter(key + "_remove") != null) { storage.deletePublic(settings.get(key)); settings.save(key, ""); }
                    } catch (StorageService.UploadException e) { Flash.err(ra, e.getMessage()); }
                }
                case "checkbox" -> settings.save(key, req.getParameter(key) != null ? "1" : "0");
                default -> {
                    for (String sfx : bi ? new String[]{"_mr", "_en"} : new String[]{""}) {
                        String v = Optional.ofNullable(req.getParameter(key + sfx)).orElse("").trim();
                        if ("html".equals(type)) v = ViewHelper.clean(v);
                        if (key.equals("map_embed") && !v.isEmpty()) {
                            java.util.regex.Matcher mm = java.util.regex.Pattern.compile("src=\"([^\"]+)\"").matcher(v);
                            if (mm.find()) v = mm.group(1);
                            if (!v.matches("^https://(www\\.)?google\\.[a-z.]+/maps/embed.*")) {
                                Flash.err(ra, tt.t("Map URL must be a Google Maps embed link.", "नकाशा URL Google Maps embed लिंक असावी."));
                                continue;
                            }
                        }
                        settings.save(key + sfx, v);
                    }
                }
            }
        }
        Flash.ok(ra, tt.t("Settings saved.", "सेटिंग्ज जतन केल्या."));
        return "redirect:/admin/settings";
    }

    // ------------------------------------------------------------------ theme & layout

    @GetMapping("/theme")
    public String themePage() { return "admin/theme"; }

    @PostMapping("/theme")
    public String themeSave(MultipartHttpServletRequest req, RedirectAttributes ra) throws IOException {
        if (req.getParameter("reset") != null) {
            for (String k : List.of("theme_primary", "theme_secondary", "theme_accent")) settings.save(k, "");
            Flash.ok(ra, tt.t("Colours reset to the preset.", "रंग पूर्वनिर्धारित संचावर परत आणले."));
            return "redirect:/admin/theme";
        }
        String preset = req.getParameter("theme_preset");
        settings.save("theme_preset", ThemeService.PRESETS.stream().anyMatch(p -> p.key().equals(preset)) ? preset : "saffron");
        boolean custom = req.getParameter("use_custom") != null;
        for (String k : List.of("theme_primary", "theme_secondary", "theme_accent")) {
            String v = req.getParameter(k);
            settings.save(k, custom && v != null && v.matches("^#[0-9a-fA-F]{6}$") ? v : "");
        }
        String font = req.getParameter("theme_font");
        settings.save("theme_font", ThemeService.FONTS.stream().anyMatch(f -> f.key().equals(font)) ? font : "mukta");
        settings.save("theme_header", pick(req.getParameter("theme_header"), "classic", "centered", "minimal"));
        settings.save("layout_width", pick(req.getParameter("layout_width"), "full", "boxed"));
        settings.save("card_style", pick(req.getParameter("card_style"), "soft", "flat", "bordered"));
        settings.save("hero_style", pick(req.getParameter("hero_style"), "slider", "split", "compact"));
        settings.save("footer_style", pick(req.getParameter("footer_style"), "dark", "light"));
        settings.save("corner_radius", String.valueOf(Math.max(0, Math.min(28, AdminApplicationsController.parseInt(req.getParameter("corner_radius"), 14)))));
        for (String k : List.of("hero_title_mr", "hero_title_en", "hero_sub_mr", "hero_sub_en")) {
            String v = Optional.ofNullable(req.getParameter(k)).orElse("").trim();
            settings.save(k, v.length() > 300 ? v.substring(0, 300) : v);
        }
        try {
            StorageService.Stored s = storage.storePublic(req.getFile("hero_image"), StorageService.IMAGES, "site", 8);
            if (s != null) { storage.deletePublic(settings.get("hero_image")); settings.save("hero_image", s.path()); }
        } catch (StorageService.UploadException e) { Flash.err(ra, e.getMessage()); }

        String[] order = Optional.ofNullable(req.getParameterValues("order")).orElse(new String[0]);
        Set<String> on = new HashSet<>(Arrays.asList(Optional.ofNullable(req.getParameterValues("on")).orElse(new String[0])));
        List<Map<String, Object>> out = new ArrayList<>();
        for (String id : order) if (ThemeService.SECTIONS.containsKey(id)) out.add(Map.<String, Object>of("id", id, "on", on.contains(id) ? 1 : 0));
        settings.save("home_sections", json.writeValueAsString(out));

        Flash.ok(ra, tt.t("Theme & layout saved. Open the website to see the changes.", "थीम व मांडणी जतन झाली. बदल पाहण्यासाठी वेबसाइट उघडा."));
        return "redirect:/admin/theme";
    }

    private static String pick(String v, String... allowed) { return Arrays.asList(allowed).contains(v) ? v : allowed[0]; }

    // ------------------------------------------------------------------ messages

    @GetMapping("/messages")
    public String messagesPage(@RequestParam(required = false, defaultValue = "") String kind, @RequestParam(required = false) Integer page, Model m) {
        PageRequest pr = PageRequest.of(page == null || page < 1 ? 0 : page - 1, 20);
        boolean valid = List.of("contact", "complaint", "suggestion").contains(kind);
        m.addAttribute("items", valid ? messages.findByKindOrderByIdDesc(kind, pr) : messages.findAllByOrderByIdDesc(pr));
        m.addAttribute("kind", valid ? kind : "");
        return "admin/messages";
    }

    @PostMapping("/messages/{id}")
    public String messageUpdate(@PathVariable Long id, @RequestParam String status, @RequestParam(required = false, defaultValue = "") String reply, RedirectAttributes ra) {
        Message x = messages.findById(id).orElseThrow(NotFoundException::new);
        x.status = List.of("NEW", "IN_PROGRESS", "CLOSED").contains(status) ? status : "NEW";
        x.reply = reply.length() > 2000 ? reply.substring(0, 2000) : reply;
        messages.save(x);
        Flash.ok(ra, tt.t("Updated.", "अद्ययावत केले."));
        return "redirect:/admin/messages";
    }

    // ------------------------------------------------------------------ users

    @GetMapping("/users")
    public String usersPage(@RequestParam(required = false) Long edit, Model m) {
        m.addAttribute("users", users.findAll());
        m.addAttribute("edit", edit == null ? null : users.findById(edit).orElse(null));
        return "admin/users";
    }

    @PostMapping("/users")
    public String usersSave(@RequestParam Map<String, String> p, RedirectAttributes ra) {
        long id = AdminApplicationsController.parseInt(p.get("id"), 0);
        String fullName = p.getOrDefault("full_name", "").trim();
        String role = List.of("admin", "officer", "operator").contains(p.get("role")) ? p.get("role") : "operator";
        boolean active = p.containsKey("active");
        String pw = p.getOrDefault("password", "");
        if (fullName.isEmpty()) { Flash.err(ra, tt.t("Name is required.", "नाव आवश्यक आहे.")); return "redirect:/admin/users"; }
        if (!pw.isEmpty() && pw.length() < 8) { Flash.err(ra, tt.t("Password must be at least 8 characters.", "पासवर्ड किमान ८ अक्षरांचा असावा.")); return "redirect:/admin/users"; }
        User u;
        if (id > 0) {
            u = users.findById(id).orElseThrow(NotFoundException::new);
            if (u.id.equals(auth.current().id) && (!"admin".equals(role) || !active)) {
                Flash.err(ra, tt.t("You cannot remove your own admin access.", "आपण स्वतःचा प्रशासक प्रवेश काढू शकत नाही."));
                return "redirect:/admin/users";
            }
            if (!pw.isEmpty()) { u.passwordHash = encoder.encode(pw); u.mustChangePassword = true; }
        } else {
            String un = p.getOrDefault("username", "").trim().toLowerCase();
            if (!un.matches("[a-z0-9._-]{3,60}") || pw.isEmpty()) { Flash.err(ra, tt.t("Valid username and password are required.", "योग्य वापरकर्ता नाव व पासवर्ड आवश्यक.")); return "redirect:/admin/users"; }
            if (users.findByUsername(un).isPresent()) { Flash.err(ra, tt.t("Username already exists.", "हे वापरकर्ता नाव आधीच आहे.")); return "redirect:/admin/users"; }
            u = new User();
            u.username = un;
            u.passwordHash = encoder.encode(pw);
            u.mustChangePassword = true;
        }
        u.fullName = fullName.length() > 150 ? fullName.substring(0, 150) : fullName;
        u.designation = PublicController.cut(p.get("designation"), 150);
        u.role = role;
        u.active = active;
        users.save(u);
        Flash.ok(ra, tt.t("User saved.", "वापरकर्ता जतन केला."));
        return "redirect:/admin/users";
    }

    // ------------------------------------------------------------------ backup (JSON export of all data)

    @GetMapping("/backup")
    public void backup(HttpServletResponse res) throws IOException {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("exportedAt", LocalDateTime.now().toString());
        all.put("settings", settingRepo.findAll());
        all.put("users", users.findAll().stream().map(u -> Map.of("username", u.username, "fullName", u.fullName, "role", u.role)).toList());
        all.put("members", members.findAll());
        all.put("posts", posts.findAll());
        all.put("media", media.findAll());
        all.put("birthdays", birthdays.findAll());
        all.put("documentTypes", docTypes.findAll());
        all.put("applications", apps.findAll());
        all.put("applicationFiles", files.findAll());
        all.put("applicationHistory", history.findAll());
        all.put("certificates", certs.findAll());
        all.put("notifications", notes.findAll());
        all.put("messages", messages.findAll());
        res.setContentType("application/json; charset=UTF-8");
        res.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"gp-backup-" + LocalDate.now() + ".json\"");
        json.copy().enable(SerializationFeature.INDENT_OUTPUT).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).writeValue(res.getOutputStream(), all);
    }
}
