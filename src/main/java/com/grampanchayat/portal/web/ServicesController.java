package com.grampanchayat.portal.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grampanchayat.portal.config.AppProperties;
import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.*;

/** Citizen side of online services: apply, track, verify. */
@Controller
public class ServicesController {
    private final DocumentTypeRepo docTypes;
    private final ApplicationRepo apps;
    private final ApplicationFileRepo files;
    private final ApplicationHistoryRepo history;
    private final CertificateRepo certs;
    private final StorageService storage;
    private final CaptchaService captcha;
    private final NotificationService notifier;
    private final CertificateService certService;
    private final SettingsService settings;
    private final ViewHelper tt;
    private final ObjectMapper json;
    private final AppProperties props;

    public ServicesController(DocumentTypeRepo docTypes, ApplicationRepo apps, ApplicationFileRepo files, ApplicationHistoryRepo history,
                              CertificateRepo certs, StorageService storage, CaptchaService captcha, NotificationService notifier,
                              CertificateService certService, SettingsService settings, ViewHelper tt, ObjectMapper json, AppProperties props) {
        this.docTypes = docTypes; this.apps = apps; this.files = files; this.history = history; this.certs = certs; this.storage = storage;
        this.captcha = captcha; this.notifier = notifier; this.certService = certService; this.settings = settings; this.tt = tt;
        this.json = json; this.props = props;
    }

    @GetMapping("/services")
    public String index(Model m) {
        m.addAttribute("docTypes", docTypes.findByActiveTrueOrderBySortOrderAscIdAsc());
        return "public/services";
    }

    private DocumentType byCode(String code) { return docTypes.findByCodeAndActiveTrue(code).orElseThrow(NotFoundException::new); }

    @GetMapping("/services/{code}")
    public String show(@PathVariable String code, Model m, HttpSession session) {
        DocumentType dt = byCode(code);
        m.addAttribute("dt", dt);
        m.addAttribute("fields", tt.extraFields(dt));
        m.addAttribute("captchaQ", captcha.question(session, "apply"));
        m.addAttribute("maxMb", props.uploadMaxMb());
        if (!m.containsAttribute("form")) m.addAttribute("form", Map.of("village", settings.l("village_name")));
        return "public/service_apply";
    }

    @PostMapping("/services/{code}")
    @Transactional
    public String submit(@PathVariable String code, @RequestParam Map<String, String> form,
                         @RequestParam(value = "docs", required = false) List<MultipartFile> docs,
                         HttpSession session, RedirectAttributes ra) {
        DocumentType dt = byCode(code);
        List<String> errors = new ArrayList<>();
        String fullName = form.getOrDefault("full_name", "").trim(), mobile = form.getOrDefault("mobile", "").trim(),
                address = form.getOrDefault("address", "").trim(), email = form.getOrDefault("email", "").trim();
        if (fullName.isEmpty()) errors.add(tt.msg("field_required", tt.msg("full_name")));
        if (mobile.isEmpty()) errors.add(tt.msg("field_required", tt.msg("mobile")));
        else if (!mobile.matches("[6-9]\\d{9}")) errors.add(tt.msg("invalid_mobile"));
        if (address.isEmpty()) errors.add(tt.msg("field_required", tt.msg("address")));
        if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) errors.add(tt.msg("field_required", tt.msg("email")));
        String aadhaar = null;
        if (dt.aadhaarRequired) {
            String d = form.getOrDefault("aadhaar", "").replaceAll("\\D", "");
            if (d.length() != 12) errors.add(tt.msg("invalid_aadhaar"));
            else aadhaar = "XXXX-XXXX-" + d.substring(8);   // only the last 4 digits are stored
        }
        Map<String, String> extra = new LinkedHashMap<>();
        for (Map<String, Object> fd : tt.extraFields(dt)) {
            String key = String.valueOf(fd.get("key"));
            String v = form.getOrDefault("x_" + key, "").trim();
            if (v.length() > 1000) v = v.substring(0, 1000);
            if (Boolean.TRUE.equals(fd.get("required")) && v.isEmpty()) errors.add(tt.msg("field_required", tt.fieldLabel(fd)));
            extra.put(key, v);
        }
        if (form.get("declaration") == null) errors.add(tt.msg("must_accept"));
        if (!captcha.check(session, "apply", form.get("captcha"))) errors.add(tt.msg("captcha_wrong"));

        List<MultipartFile> uploads = docs == null ? List.of() : docs.stream().filter(f -> f != null && !f.isEmpty()).limit(8).toList();
        boolean docsNeeded = !(blank(dt.requiredDocsEn) && blank(dt.requiredDocsMr));
        if (uploads.isEmpty() && docsNeeded) errors.add(tt.msg("need_docs"));

        List<StorageService.Stored> stored = new ArrayList<>();
        if (errors.isEmpty()) {
            for (MultipartFile f : uploads) {
                try { stored.add(storage.storePrivate(f, StorageService.DOCS, "applications")); }
                catch (StorageService.UploadException e) { errors.add(e.getMessage() + " (" + f.getOriginalFilename() + ")"); }
            }
        }
        if (!errors.isEmpty()) {
            stored.forEach(s -> storage.deletePrivate(s.path()));
            Flash.errs(ra, errors);
            Map<String, String> keep = new HashMap<>(form);
            keep.remove("captcha"); keep.remove("_csrf"); keep.remove("aadhaar");
            ra.addFlashAttribute("form", keep);
            return "redirect:/services/" + code + "#apply";
        }

        Application a = new Application();
        a.documentTypeId = dt.id;
        a.fullName = PublicController.cut(fullName, 150);
        a.relativeName = PublicController.cut(form.get("relative_name"), 150);
        a.mobile = mobile;
        a.email = email.isEmpty() ? null : PublicController.cut(email, 150);
        a.aadhaarMasked = aadhaar;
        a.address = PublicController.cut(address, 1000);
        a.ward = PublicController.cut(form.get("ward"), 30);
        String village = PublicController.cut(form.get("village"), 100);
        a.village = village != null ? village : settings.l("village_name");
        a.purpose = PublicController.cut(form.get("purpose"), 500);
        try { a.extraData = json.writeValueAsString(extra); } catch (Exception e) { a.extraData = "{}"; }
        a.lang = tt.lang();
        apps.save(a);
        a.appNo = settings.get("gp_code", "GP").toUpperCase() + String.format("%02d", LocalDateTime.now().getYear() % 100) + String.format("%06d", a.id);
        apps.save(a);
        for (StorageService.Stored s : stored) {
            ApplicationFile af = new ApplicationFile();
            af.applicationId = a.id; af.storedName = s.path(); af.originalName = s.originalName(); af.mime = s.mime(); af.size = s.size();
            files.save(af);
        }
        history.save(new ApplicationHistory(a.id, "SUBMITTED", null, null));
        notifier.notify(a, (tt.mr() ? "आपला अर्ज क्र. " + a.appNo + " प्राप्त झाला. - " : "Your application no. " + a.appNo + " has been received. - ") + settings.l("gp_name"));
        session.setAttribute("lastApp", a.appNo);
        markTracked(session, a.id);
        return "redirect:/application/submitted";
    }

    @GetMapping("/application/submitted")
    public String submitted(HttpSession session, Model m) {
        Object no = session.getAttribute("lastApp");
        if (no == null) return "redirect:/services";
        Application a = apps.findByAppNo(no.toString()).orElseThrow(NotFoundException::new);
        m.addAttribute("app", a);
        m.addAttribute("dt", docTypes.findById(a.documentTypeId).orElse(null));
        return "public/service_submitted";
    }

    @RequestMapping(value = "/track", method = {RequestMethod.GET, RequestMethod.POST})
    public String track(@RequestParam(name = "app_no", required = false) String appNo, @RequestParam(required = false) String mobile,
                        HttpSession session, Model m) {
        String no = appNo == null ? "" : appNo.trim().toUpperCase();
        String mob = mobile == null ? "" : mobile.trim();
        m.addAttribute("no", no);
        m.addAttribute("mobile", mob);
        m.addAttribute("searched", false);
        if (!no.isEmpty() && !mob.isEmpty()) {
            Integer tries = (Integer) session.getAttribute("trackTries");
            tries = tries == null ? 1 : tries + 1;
            session.setAttribute("trackTries", tries);
            if (tries > 30) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
            m.addAttribute("searched", true);
            apps.findByAppNoAndMobile(no, mob).ifPresent(a -> {
                markTracked(session, a.id);
                m.addAttribute("app", a);
                m.addAttribute("dt", docTypes.findById(a.documentTypeId).orElse(null));
                m.addAttribute("history", history.findByApplicationIdOrderByIdAsc(a.id));
                m.addAttribute("cert", certs.findFirstByApplicationIdAndRevokedFalseOrderByIdDesc(a.id).orElse(null));
            });
        }
        m.addAttribute("flow", List.of("SUBMITTED", "UNDER_VERIFICATION", "APPROVED", "DOCUMENT_GENERATED", "READY_FOR_COLLECTION"));
        return "public/track";
    }

    @GetMapping("/track/certificate/{appId}")
    public String citizenCertificate(@PathVariable Long appId, @RequestParam(required = false) String l, HttpSession session,
                                     HttpServletRequest req, Model m) {
        @SuppressWarnings("unchecked") Set<Long> tracked = (Set<Long>) session.getAttribute("tracked");
        if (!settings.on("citizen_download") || tracked == null || !tracked.contains(appId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        Certificate c = certs.findFirstByApplicationIdAndRevokedFalseOrderByIdDesc(appId).orElseThrow(NotFoundException::new);
        return certificatePage(c, l, false, req, m);
    }

    @GetMapping("/verify")
    public String verify(@RequestParam(required = false, defaultValue = "") String code, Model m) {
        String c = code.trim().toUpperCase();
        m.addAttribute("code", c);
        if (!c.isEmpty()) {
            certs.findByCode(c).ifPresent(cert -> {
                m.addAttribute("cert", cert);
                apps.findById(cert.applicationId).ifPresent(a -> {
                    m.addAttribute("app", a);
                    m.addAttribute("dt", docTypes.findById(a.documentTypeId).orElse(null));
                });
            });
        }
        return "public/verify";
    }

    /** Shared with the admin panel: renders the printable A4 certificate. */
    public String certificatePage(Certificate c, String l, boolean isAdmin, HttpServletRequest req, Model m) {
        Application a = apps.findById(c.applicationId).orElseThrow(NotFoundException::new);
        DocumentType dt = docTypes.findById(a.documentTypeId).orElseThrow(NotFoundException::new);
        List<String> avail = c.langs();
        List<String> pages;
        if ("both".equals(l) && avail.size() == 2) pages = avail;                 // Marathi page + English page
        else if (l != null && avail.contains(l)) pages = List.of(l);
        else pages = List.of(avail.contains(tt.lang()) ? tt.lang() : avail.get(0));
        String lng = pages.size() == 2 ? "both" : pages.get(0);
        String host = props.baseUrl() != null && !props.baseUrl().isBlank() ? props.baseUrl().replaceAll("/$", "")
                : req.getScheme() + "://" + req.getServerName() + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort()) + req.getContextPath();
        m.addAttribute("cert", c);
        m.addAttribute("app", a);
        m.addAttribute("dt", dt);
        m.addAttribute("l", lng);
        m.addAttribute("isAdmin", isAdmin);
        m.addAttribute("host", host);
        Map<String, String> bodies = new LinkedHashMap<>();
        for (String pl : pages) bodies.put(pl, certService.body(c, pl));
        m.addAttribute("pages", pages);
        m.addAttribute("avail", avail);
        m.addAttribute("bodies", bodies);
        m.addAttribute("backUrl", "manual".equals(a.source) ? "/admin/manual-certificate" : "/admin/applications/" + a.id);
        m.addAttribute("qr", settings.get("show_qr", "1").equals("1") ? certService.qrDataUri(host + "/verify?code=" + c.verifyCode) : "");
        return "certificate";
    }

    @SuppressWarnings("unchecked")
    private static void markTracked(HttpSession s, Long id) {
        Set<Long> t = (Set<Long>) s.getAttribute("tracked");
        if (t == null) { t = new HashSet<>(); s.setAttribute("tracked", t); }
        t.add(id);
    }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
