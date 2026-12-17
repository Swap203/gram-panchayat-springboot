package com.grampanchayat.portal.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Manual certificate: office staff fill the form themselves (walk-in applicant, old records,
 * no online application) and issue a numbered, verifiable certificate in Marathi, English or both.
 * Restricted to Approving Officers and Administrators, because issuing is an approval.
 */
@Controller
@RequestMapping("/admin/manual-certificate")
@PreAuthorize("hasAnyRole('ADMIN','OFFICER')")
public class ManualCertificateController {

    /** A field of the manual form. Text fields can be written in Marathi and English; dates are shared. */
    public record FieldDef(String key, String en, String mr, String type, boolean required) {
        public String label(boolean marathi) { return marathi ? mr : en; }
    }

    /** Everything the user typed: language choice, per-language values and single values. Kept in session after an error. */
    public static class FormState implements java.io.Serializable {
        public String lang = "mr";
        public Map<String, Map<String, String>> v = new HashMap<>();   // key -> {mr, en}
        public Map<String, String> single = new HashMap<>();           // mobile, ward, aadhaar and date fields
        public String note = "";
        public String val(String key, String l) { return v.getOrDefault(key, Map.of()).getOrDefault(l, ""); }
        public String one(String key) { return single.getOrDefault(key, ""); }
    }

    private static final List<FieldDef> COMMON = List.of(
            new FieldDef("full_name", "Applicant / holder full name", "अर्जदार / धारकाचे पूर्ण नाव", "text", true),
            new FieldDef("relative_name", "Father's / Husband's name", "वडिलांचे / पतीचे नाव", "text", false),
            new FieldDef("address", "Address", "पत्ता", "textarea", true),
            new FieldDef("village", "Village", "गाव", "text", false),
            new FieldDef("purpose", "Purpose", "उद्देश", "text", false));

    private final DocumentTypeRepo docTypes;
    private final ApplicationRepo apps;
    private final ApplicationHistoryRepo history;
    private final CertificateRepo certs;
    private final CertificateService certService;
    private final SettingsService settings;
    private final AuthService auth;
    private final ViewHelper tt;
    private final ObjectMapper json;

    public ManualCertificateController(DocumentTypeRepo docTypes, ApplicationRepo apps, ApplicationHistoryRepo history, CertificateRepo certs,
                                       CertificateService certService, SettingsService settings, AuthService auth, ViewHelper tt, ObjectMapper json) {
        this.docTypes = docTypes; this.apps = apps; this.history = history; this.certs = certs; this.certService = certService;
        this.settings = settings; this.auth = auth; this.tt = tt; this.json = json;
    }

    private static List<String> langs(String choice) {
        return "both".equals(choice) ? List.of("mr", "en") : List.of("en".equals(choice) ? "en" : "mr");
    }

    private List<FieldDef> extraDefs(DocumentType dt) {
        List<FieldDef> out = new ArrayList<>();
        for (Map<String, Object> fd : tt.extraFields(dt)) {
            String en = String.valueOf(fd.get("en"));
            out.add(new FieldDef(String.valueOf(fd.get("key")), en, fd.get("mr") == null ? en : String.valueOf(fd.get("mr")),
                    fd.get("type") == null ? "text" : String.valueOf(fd.get("type")), Boolean.TRUE.equals(fd.get("required"))));
        }
        return out;
    }

    private DocumentType byCode(String code) { return docTypes.findByCode(code).orElseThrow(NotFoundException::new); }

    // ------------------------------------------------------------------ screens

    @GetMapping
    public String index(Model m) {
        List<DocumentType> types = new ArrayList<>(docTypes.findAllByOrderBySortOrderAscIdAsc());
        types.sort(Comparator.comparing((DocumentType d) -> !d.active));
        List<Certificate> recent = certs.recentManual(PageRequest.of(0, 10));
        Map<Long, Application> appMap = new HashMap<>();
        apps.findAllById(recent.stream().map(c -> c.applicationId).toList()).forEach(a -> appMap.put(a.id, a));
        Map<Long, DocumentType> typeMap = new HashMap<>();
        types.forEach(d -> typeMap.put(d.id, d));
        m.addAttribute("docTypes", types);
        m.addAttribute("recent", recent);
        m.addAttribute("appMap", appMap);
        m.addAttribute("typeMap", typeMap);
        return "admin/manual_index";
    }

    @GetMapping("/{code}")
    public String form(@PathVariable String code, HttpSession session, Model m) {
        DocumentType dt = byCode(code);
        FormState st = (FormState) session.getAttribute("manual_" + code);
        session.removeAttribute("manual_" + code);
        if (st == null) {
            st = new FormState();
            st.lang = tt.lang();
            st.v.put("village", new HashMap<>(Map.of("mr", settings.get("village_name_mr"), "en", settings.get("village_name_en"))));
        }
        return render(dt, st, null, m);
    }

    private String render(DocumentType dt, FormState st, Map<String, String> bodies, Model m) {
        m.addAttribute("dt", dt);
        m.addAttribute("common", COMMON);
        m.addAttribute("extra", extraDefs(dt));
        m.addAttribute("st", st);
        m.addAttribute("bodies", bodies);
        return "admin/manual_form";
    }

    private FormState read(DocumentType dt, Map<String, String> p, List<String> errors) {
        FormState st = new FormState();
        st.lang = List.of("mr", "en", "both").contains(p.get("cert_lang")) ? p.get("cert_lang") : "mr";
        st.note = trim(p.get("note"), 1000);
        List<FieldDef> defs = new ArrayList<>(COMMON);
        defs.addAll(extraDefs(dt));
        boolean mr = tt.mr();
        for (FieldDef fd : defs) {
            if ("date".equals(fd.type())) {
                String d = trim(p.get("v[" + fd.key() + "][date]"), 10);
                st.single.put(fd.key(), d.matches("\\d{4}-\\d{2}-\\d{2}") ? d : "");
                if (fd.required() && st.one(fd.key()).isEmpty()) errors.add(tt.msg("field_required", fd.label(mr)));
                continue;
            }
            Map<String, String> vals = new HashMap<>();
            for (String l : langs(st.lang)) {
                String val = trim(p.get("v[" + fd.key() + "][" + l + "]"), 1000);
                vals.put(l, val);
                if (fd.required() && val.isEmpty()) errors.add(tt.msg("field_required", fd.label(mr) + " (" + ("mr".equals(l) ? "मराठी" : "English") + ")"));
            }
            st.v.put(fd.key(), vals);
        }
        for (String k : List.of("mobile", "ward", "aadhaar")) st.single.put(k, trim(p.get(k), 30));
        if (!st.one("mobile").isEmpty() && !st.one("mobile").matches("[6-9]\\d{9}")) errors.add(tt.msg("invalid_mobile"));
        String aadhaarDigits = st.one("aadhaar").replaceAll("\\D", "");
        if ((!st.one("aadhaar").isEmpty() || dt.aadhaarRequired) && aadhaarDigits.length() != 12) errors.add(tt.msg("invalid_aadhaar"));
        return st;
    }

    /** An application-shaped object holding one language's values, so the normal template engine can fill it. */
    private Application appFor(FormState st, String l, DocumentType dt) {
        String other = "mr".equals(l) ? "en" : "mr";
        java.util.function.Function<String, String> pick = k -> {
            String v = st.val(k, l);
            return v.isEmpty() ? st.val(k, other) : v;
        };
        Map<String, String> extra = new LinkedHashMap<>();
        for (FieldDef fd : extraDefs(dt)) extra.put(fd.key(), "date".equals(fd.type()) ? st.one(fd.key()) : pick.apply(fd.key()));
        Application a = new Application();
        a.documentTypeId = dt.id;
        a.fullName = pick.apply("full_name");
        a.relativeName = blankToNull(pick.apply("relative_name"));
        a.address = pick.apply("address");
        a.village = blankToNull(pick.apply("village"));
        a.purpose = blankToNull(pick.apply("purpose"));
        a.ward = blankToNull(st.one("ward"));
        a.mobile = st.one("mobile");
        String digits = st.one("aadhaar").replaceAll("\\D", "");
        a.aadhaarMasked = digits.length() == 12 ? "XXXX-XXXX-" + digits.substring(8) : null;
        a.appNo = "";
        try { a.extraData = json.writeValueAsString(extra); } catch (Exception e) { a.extraData = "{}"; }
        return a;
    }

    @PostMapping("/{code}")
    @Transactional
    public String post(@PathVariable String code, @RequestParam Map<String, String> p, HttpSession session, Model m, RedirectAttributes ra) {
        DocumentType dt = byCode(code);
        List<String> errors = new ArrayList<>();
        FormState st = read(dt, p, errors);
        List<String> langs = langs(st.lang);
        if (!errors.isEmpty()) {
            session.setAttribute("manual_" + code, st);
            Flash.errs(ra, errors);
            return "redirect:/admin/manual-certificate/" + code;
        }

        // Step 1: preview – fill the templates so the officer can check and edit the wording.
        if (!"issue".equals(p.get("action"))) {
            Map<String, String> bodies = new LinkedHashMap<>();
            for (String l : langs) {
                Application a = appFor(st, l, dt);
                a.appNo = "{{app_no}}";
                bodies.put(l, certService.fill(template(dt, l), certService.placeholders(a, dt, "{{cert_no}}", LocalDateTime.now(), l)));
            }
            return render(dt, st, bodies, m);
        }

        // Step 2: issue.
        User u = auth.current();
        String primary = langs.get(0);
        Application a = appFor(st, primary, dt);
        a.status = "DOCUMENT_GENERATED";
        a.remarks = st.note.isEmpty() ? null : st.note;
        a.lang = primary;
        a.source = "manual";
        a.approvedBy = u.id;
        a.approvedAt = LocalDateTime.now();
        a.fullName = cut(a.fullName, 150);
        a.relativeName = cut(a.relativeName, 150);
        a.village = cut(a.village, 100);
        a.purpose = cut(a.purpose, 500);
        apps.save(a);
        a.appNo = "M" + settings.get("gp_code", "GP").toUpperCase() + String.format("%02d", LocalDateTime.now().getYear() % 100) + String.format("%06d", a.id);
        apps.save(a);

        Certificate c = new Certificate();
        c.certNo = certService.nextCertNo(dt);
        c.applicationId = a.id;
        c.verifyCode = certService.newVerifyCode();
        c.issuedAt = LocalDateTime.now();
        c.issuedBy = u.id;
        c.signatory = u.fullName + (u.designation != null && !u.designation.isBlank() ? ", " + u.designation : "");
        c.languages = st.lang;
        for (String l : langs) {
            String edited = p.getOrDefault("body[" + l + "]", "").trim();
            String body;
            if (!edited.isEmpty()) {
                body = ViewHelper.clean(edited)
                        .replace("{{cert_no}}", HtmlUtils.htmlEscape(c.certNo))
                        .replace("{{app_no}}", HtmlUtils.htmlEscape(a.appNo));
            } else {
                Application la = appFor(st, l, dt);
                la.appNo = a.appNo;
                body = certService.fill(template(dt, l), certService.placeholders(la, dt, c.certNo, c.issuedAt, l));
            }
            if ("mr".equals(l)) c.bodyMr = body; else c.bodyEn = body;
        }
        certs.save(c);
        history.save(new ApplicationHistory(a.id, "APPROVED", tt.t("Prepared manually at the office", "कार्यालयात प्रत्यक्ष तयार केला") + (st.note.isEmpty() ? "" : " – " + st.note), u));
        history.save(new ApplicationHistory(a.id, "DOCUMENT_GENERATED", c.certNo, u));

        Flash.ok(ra, tt.t("Certificate " + c.certNo + " issued. Print it, sign and stamp it.", "दाखला " + c.certNo + " तयार झाला. प्रिंट काढून स्वाक्षरी व शिक्का मारा."));
        return "redirect:/admin/certificates/" + c.id + "?l=" + st.lang;
    }

    private static String template(DocumentType dt, String l) {
        String t = "mr".equals(l) ? dt.templateMr : dt.templateEn;
        return t == null || t.isBlank() ? ("mr".equals(l) ? dt.templateEn : dt.templateMr) : t;
    }
    private static String trim(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
    private static String cut(String s, int max) { return s == null || s.length() <= max ? s : s.substring(0, max); }
    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }
}
