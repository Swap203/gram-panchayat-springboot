package com.grampanchayat.portal.web;

import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminApplicationsController {
    private static final List<String> PENDING = List.of("SUBMITTED", "UNDER_VERIFICATION", "PENDING_DOCUMENTS");

    private final ApplicationRepo apps;
    private final ApplicationFileRepo files;
    private final ApplicationHistoryRepo history;
    private final CertificateRepo certs;
    private final DocumentTypeRepo docTypes;
    private final NotificationRepo notes;
    private final StorageService storage;
    private final NotificationService notifier;
    private final CertificateService certService;
    private final AuthService auth;
    private final ViewHelper tt;
    private final ServicesController services;

    public AdminApplicationsController(ApplicationRepo apps, ApplicationFileRepo files, ApplicationHistoryRepo history, CertificateRepo certs,
                                       DocumentTypeRepo docTypes, NotificationRepo notes, StorageService storage, NotificationService notifier,
                                       CertificateService certService, AuthService auth, ViewHelper tt, ServicesController services) {
        this.apps = apps; this.files = files; this.history = history; this.certs = certs; this.docTypes = docTypes; this.notes = notes;
        this.storage = storage; this.notifier = notifier; this.certService = certService; this.auth = auth; this.tt = tt; this.services = services;
    }

    /** Which statuses the current user may move this application to. */
    public List<String> allowedNext(Application a) {
        boolean officer = auth.isOfficer();
        List<String> next = new ArrayList<>();
        String s = a.status;
        if (s.equals("SUBMITTED") || s.equals("PENDING_DOCUMENTS")) next.add("UNDER_VERIFICATION");
        if (s.equals("SUBMITTED") || s.equals("UNDER_VERIFICATION")) next.add("PENDING_DOCUMENTS");
        if (officer && PENDING.contains(s)) { next.add("APPROVED"); next.add("REJECTED"); }
        if (s.equals("DOCUMENT_GENERATED")) next.add("READY_FOR_COLLECTION");
        if (officer && s.equals("REJECTED")) next.add("UNDER_VERIFICATION");
        return next;
    }

    private Map<Long, DocumentType> typeMap() {
        Map<Long, DocumentType> m = new HashMap<>();
        docTypes.findAll().forEach(d -> m.put(d.id, d));
        return m;
    }

    private Specification<Application> filter(Map<String, String> p) {
        return (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            String status = p.getOrDefault("status", "");
            if (Application.STATUSES.contains(status)) ps.add(cb.equal(root.get("status"), status));
            if (p.containsKey("pending")) ps.add(root.get("status").in(PENDING));
            String type = p.getOrDefault("type", "");
            if (type.matches("\\d+")) ps.add(cb.equal(root.get("documentTypeId"), Long.valueOf(type)));
            String s = p.getOrDefault("q", "").trim();
            if (!s.isEmpty()) {
                String like = "%" + s.toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(root.<String>get("appNo")), like), cb.like(cb.lower(root.<String>get("fullName")), like), cb.like(root.<String>get("mobile"), "%" + s + "%")));
            }
            String from = p.getOrDefault("from", ""), to = p.getOrDefault("to", "");
            if (from.matches("\\d{4}-\\d{2}-\\d{2}")) ps.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), LocalDate.parse(from).atStartOfDay()));
            if (to.matches("\\d{4}-\\d{2}-\\d{2}")) ps.add(cb.lessThan(root.<LocalDateTime>get("createdAt"), LocalDate.parse(to).plusDays(1).atStartOfDay()));
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    @GetMapping("/applications")
    public String list(@RequestParam Map<String, String> p, Model m) {
        int page = Math.max(0, parseInt(p.get("page"), 1) - 1);
        Page<Application> items = apps.findAll(filter(p), PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "id")));
        m.addAttribute("items", items);
        m.addAttribute("types", docTypes.findAllByOrderBySortOrderAscIdAsc());
        m.addAttribute("typeMap", typeMap());
        m.addAttribute("p", p);
        return "admin/applications";
    }

    @GetMapping("/applications/{id}")
    public String show(@PathVariable Long id, Model m) {
        Application a = apps.findById(id).orElseThrow(NotFoundException::new);
        DocumentType dt = docTypes.findById(a.documentTypeId).orElseThrow(NotFoundException::new);
        Map<String, String> labels = new HashMap<>();
        for (Map<String, Object> fd : tt.extraFields(dt)) labels.put(String.valueOf(fd.get("key")), tt.fieldLabel(fd));
        List<Certificate> cs = certs.findByApplicationIdOrderByIdDesc(id);
        m.addAttribute("app", a);
        m.addAttribute("dt", dt);
        m.addAttribute("extra", tt.extraData(a.extraData));
        m.addAttribute("labels", labels);
        m.addAttribute("files", files.findByApplicationId(id));
        m.addAttribute("history", history.findByApplicationIdOrderByIdAsc(id));
        m.addAttribute("certs", cs);
        m.addAttribute("hasValidCert", cs.stream().anyMatch(c -> !c.revoked));
        m.addAttribute("notes", notes.findByApplicationIdOrderByIdDesc(id));
        m.addAttribute("next", allowedNext(a));
        return "admin/application_show";
    }

    @PostMapping("/applications/{id}/status")
    @Transactional
    public String status(@PathVariable Long id, @RequestParam String status, @RequestParam(required = false, defaultValue = "") String remarks, RedirectAttributes ra) {
        Application a = apps.findById(id).orElseThrow(NotFoundException::new);
        if (!allowedNext(a).contains(status)) {
            Flash.err(ra, tt.t("This status change is not allowed for your role.", "ही स्थिती बदलण्याची आपल्या भूमिकेला परवानगी नाही."));
            return "redirect:/admin/applications/" + id;
        }
        String r = remarks.trim();
        if (r.length() > 2000) r = r.substring(0, 2000);
        if ((status.equals("REJECTED") || status.equals("PENDING_DOCUMENTS")) && r.isEmpty()) {
            Flash.err(ra, tt.t("Please write the reason / documents needed in remarks.", "कृपया शेऱ्यात कारण / आवश्यक कागदपत्रे लिहा."));
            return "redirect:/admin/applications/" + id;
        }
        User u = auth.current();
        a.status = status;
        if (!r.isEmpty()) a.remarks = r;
        a.updatedAt = LocalDateTime.now();
        if (status.equals("APPROVED")) { a.approvedBy = u.id; a.approvedAt = LocalDateTime.now(); }
        apps.save(a);
        history.save(new ApplicationHistory(id, status, r.isEmpty() ? null : r, u));
        boolean mr = "mr".equals(a.lang);
        String label = statusLabel(status, mr);
        notifier.notify(a, (mr ? "अर्ज क्र. " + a.appNo + " ची स्थिती: " + label : "Application " + a.appNo + " status: " + label) + (r.isEmpty() ? "" : " - " + r));
        Flash.ok(ra, tt.t("Status updated.", "स्थिती अद्ययावत केली."));
        return "redirect:/admin/applications/" + id;
    }

    private static String statusLabel(String s, boolean mr) {
        Map<String, String[]> l = Map.of(
                "SUBMITTED", new String[]{"Submitted", "सादर झाला"}, "UNDER_VERIFICATION", new String[]{"Under verification", "पडताळणी सुरू"},
                "PENDING_DOCUMENTS", new String[]{"Pending for documents", "कागदपत्रे प्रलंबित"}, "APPROVED", new String[]{"Approved", "मंजूर"},
                "REJECTED", new String[]{"Rejected", "नामंजूर"}, "DOCUMENT_GENERATED", new String[]{"Document generated", "दाखला तयार"},
                "READY_FOR_COLLECTION", new String[]{"Ready for collection", "घेण्यासाठी तयार"});
        String[] v = l.getOrDefault(s, new String[]{s, s});
        return mr ? v[1] : v[0];
    }

    @PostMapping("/applications/{id}/generate")
    @PreAuthorize("hasAnyRole('ADMIN','OFFICER')")
    @Transactional
    public String generate(@PathVariable Long id, RedirectAttributes ra) {
        Application a = apps.findById(id).orElseThrow(NotFoundException::new);
        if (!"APPROVED".equals(a.status)) {
            Flash.err(ra, tt.t("A certificate can be generated only after the application is APPROVED by an authorised officer.",
                    "अधिकृत अधिकाऱ्याने अर्ज मंजूर केल्यानंतरच दाखला तयार करता येतो."));
            return "redirect:/admin/applications/" + id;
        }
        if (certs.findFirstByApplicationIdAndRevokedFalseOrderByIdDesc(id).isPresent()) {
            Flash.err(ra, tt.t("A valid certificate already exists. Cancel it first to issue a new one.", "वैध दाखला आधीच आहे. नवीन देण्यासाठी आधी तो रद्द करा."));
            return "redirect:/admin/applications/" + id;
        }
        DocumentType dt = docTypes.findById(a.documentTypeId).orElseThrow(NotFoundException::new);
        User u = auth.current();
        Certificate c = new Certificate();
        c.certNo = certService.nextCertNo(dt);
        c.applicationId = id;
        c.verifyCode = certService.newVerifyCode();
        c.issuedAt = LocalDateTime.now();
        c.bodyMr = certService.fill(dt.templateMr != null ? dt.templateMr : dt.templateEn, certService.placeholders(a, dt, c.certNo, c.issuedAt, "mr"));
        c.bodyEn = certService.fill(dt.templateEn != null ? dt.templateEn : dt.templateMr, certService.placeholders(a, dt, c.certNo, c.issuedAt, "en"));
        c.issuedBy = u.id;
        c.signatory = u.fullName + (u.designation != null && !u.designation.isBlank() ? ", " + u.designation : "");
        certs.save(c);
        a.status = "DOCUMENT_GENERATED";
        a.updatedAt = LocalDateTime.now();
        apps.save(a);
        history.save(new ApplicationHistory(id, "DOCUMENT_GENERATED", c.certNo, u));
        boolean mr = "mr".equals(a.lang);
        notifier.notify(a, mr ? "अर्ज क्र. " + a.appNo + ": आपला दाखला तयार झाला आहे. क्र. " + c.certNo : "Application " + a.appNo + ": your certificate " + c.certNo + " is ready.");
        Flash.ok(ra, tt.t("Certificate generated. Print it, sign and stamp it.", "दाखला तयार झाला. प्रिंट काढून स्वाक्षरी व शिक्का मारा."));
        return "redirect:/admin/certificates/" + c.id;
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<FileSystemResource> file(@PathVariable Long id, @RequestParam(required = false) String dl) {
        ApplicationFile f = files.findById(id).orElseThrow(NotFoundException::new);
        Path p = storage.privateFile(f.storedName);
        if (p == null) throw new NotFoundException();
        ContentDisposition cd = (dl != null ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(f.originalName, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.mime))
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(new FileSystemResource(p));
    }

    @GetMapping("/certificates")
    public String certificates(@RequestParam(required = false, defaultValue = "") String q, @RequestParam(required = false) Integer page, Model m) {
        Page<Certificate> items = certs.search(q.trim(), PageRequest.of(page == null || page < 1 ? 0 : page - 1, 25));
        Map<Long, Application> appMap = new HashMap<>();
        apps.findAllById(items.getContent().stream().map(c -> c.applicationId).toList()).forEach(a -> appMap.put(a.id, a));
        m.addAttribute("items", items);
        m.addAttribute("appMap", appMap);
        m.addAttribute("typeMap", typeMap());
        m.addAttribute("q", q);
        return "admin/certificates";
    }

    @GetMapping("/certificates/{id}")
    public String print(@PathVariable Long id, @RequestParam(required = false) String l, HttpServletRequest req, Model m) {
        Certificate c = certs.findById(id).orElseThrow(NotFoundException::new);
        return services.certificatePage(c, l, true, req, m);
    }

    @PostMapping("/certificates/{id}/revoke")
    @PreAuthorize("hasAnyRole('ADMIN','OFFICER')")
    @Transactional
    public String revoke(@PathVariable Long id, RedirectAttributes ra) {
        Certificate c = certs.findById(id).orElseThrow(NotFoundException::new);
        c.revoked = true;
        certs.save(c);
        apps.findById(c.applicationId).ifPresent(a -> { a.status = "APPROVED"; a.updatedAt = LocalDateTime.now(); apps.save(a); });
        history.save(new ApplicationHistory(c.applicationId, "APPROVED", tt.t("Certificate cancelled: ", "दाखला रद्द: ") + c.certNo, auth.current()));
        Flash.ok(ra, tt.t("Certificate cancelled. The application is back to APPROVED and a fresh certificate can be generated.",
                "दाखला रद्द केला. अर्ज पुन्हा मंजूर स्थितीत आहे व नवीन दाखला तयार करता येईल."));
        return "redirect:/admin/applications/" + c.applicationId;
    }

    @GetMapping("/reports")
    public String reports(@RequestParam Map<String, String> p, Model m, HttpServletResponse res) throws IOException {
        List<Application> all = apps.findAll(filter(p), Sort.by("id"));
        Map<Long, DocumentType> types = typeMap();
        if ("csv".equals(p.get("export"))) {
            res.setContentType("text/csv; charset=UTF-8");
            res.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"applications-" + LocalDate.now() + ".csv\"");
            PrintWriter w = res.getWriter();
            w.write('﻿');   // BOM so Excel shows Marathi correctly
            w.println("App No,Document,Applicant,Father/Husband,Mobile,Ward,Status,Applied On,Approved On,Remarks");
            for (Application a : all) {
                DocumentType d = types.get(a.documentTypeId);
                w.println(String.join(",", csv(a.appNo), csv(d == null ? "" : d.nameEn), csv(a.fullName), csv(a.relativeName), csv(a.mobile),
                        csv(a.ward), csv(a.status), csv(String.valueOf(a.createdAt)), csv(a.approvedAt == null ? "" : a.approvedAt.toString()), csv(a.remarks)));
            }
            w.flush();
            return null;
        }
        Map<Long, Map<String, Integer>> matrix = new LinkedHashMap<>();
        Map<String, Integer> colTotals = new LinkedHashMap<>();
        Application.STATUSES.forEach(s -> colTotals.put(s, 0));
        for (Application a : all) {
            matrix.computeIfAbsent(a.documentTypeId, k -> new HashMap<>()).merge(a.status, 1, Integer::sum);
            colTotals.merge(a.status, 1, Integer::sum);
        }
        m.addAttribute("matrix", matrix);
        m.addAttribute("colTotals", colTotals);
        m.addAttribute("grand", all.size());
        m.addAttribute("typeMap", types);
        m.addAttribute("types", docTypes.findAllByOrderBySortOrderAscIdAsc());
        m.addAttribute("certCount", certs.countByRevokedFalse());
        m.addAttribute("p", p);
        return "admin/reports";
    }

    private static String csv(String s) {
        if (s == null) return "";
        return "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\"";
    }
    static int parseInt(String s, int def) { try { return Integer.parseInt(s); } catch (Exception e) { return def; } }
}
