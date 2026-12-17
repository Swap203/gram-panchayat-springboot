package com.grampanchayat.portal.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import com.grampanchayat.portal.service.ContentRegistry.Def;
import com.grampanchayat.portal.service.ContentRegistry.Field;
import org.springframework.beans.ConfigurablePropertyAccessor;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Generic add / edit / delete for every website section described in ContentRegistry, plus album photos & videos. */
@Controller
@RequestMapping("/admin")
public class AdminContentController {
    private final ContentRegistry registry;
    private final PostRepo posts;
    private final MemberRepo members;
    private final BirthdayRepo birthdays;
    private final DocumentTypeRepo docTypes;
    private final ApplicationRepo apps;
    private final MediaRepo media;
    private final StorageService storage;
    private final AuthService auth;
    private final ViewHelper tt;
    private final ObjectMapper json;

    public AdminContentController(ContentRegistry registry, PostRepo posts, MemberRepo members, BirthdayRepo birthdays, DocumentTypeRepo docTypes,
                                  ApplicationRepo apps, MediaRepo media, StorageService storage, AuthService auth, ViewHelper tt, ObjectMapper json) {
        this.registry = registry; this.posts = posts; this.members = members; this.birthdays = birthdays; this.docTypes = docTypes;
        this.apps = apps; this.media = media; this.storage = storage; this.auth = auth; this.tt = tt; this.json = json;
    }

    // ------------------------------------------------------------------ entity plumbing

    private Def def(String key) {
        Def d = registry.get(key);
        if (d == null) throw new NotFoundException();
        if (!auth.has(d.roles().toArray(new String[0]))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return d;
    }

    private Object find(Def d, Long id) {
        Optional<?> o = switch (d.kind()) {
            case "post" -> posts.findById(id).filter(p -> d.types().contains(p.type));
            case "member" -> members.findById(id);
            case "birthday" -> birthdays.findById(id);
            default -> docTypes.findById(id);
        };
        return o.orElseThrow(NotFoundException::new);
    }

    private Object create(Def d) {
        return switch (d.kind()) {
            case "post" -> { Post p = new Post(); p.type = d.types().get(0); yield p; }
            case "member" -> new Member();
            case "birthday" -> new Birthday();
            default -> new DocumentType();
        };
    }

    private void save(Object e) {
        if (e instanceof Post p) posts.save(p);
        else if (e instanceof Member m) members.save(m);
        else if (e instanceof Birthday b) birthdays.save(b);
        else if (e instanceof DocumentType d) docTypes.save(d);
    }

    private Page<?> page(Def d, String q, int page) {
        PageRequest pr = PageRequest.of(page, 25);
        return switch (d.kind()) {
            case "post" -> posts.adminList(d.types(), q, pr);
            case "member" -> members.search(q, pr);
            case "birthday" -> birthdays.search(q, pr);
            default -> docTypes.adminSearch(q, pr);
        };
    }

    private static Long idOf(Object e) { return (Long) PropertyAccessorFactory.forDirectFieldAccess(e).getPropertyValue("id"); }

    /** Current values keyed by input name (bilingual fields become nameMr / nameEn). */
    private Map<String, Object> values(Def d, Object e) {
        ConfigurablePropertyAccessor acc = PropertyAccessorFactory.forDirectFieldAccess(e);
        Map<String, Object> v = new HashMap<>();
        for (Field f : d.fields()) {
            if (f.bi()) { v.put(f.name() + "Mr", acc.getPropertyValue(f.name() + "Mr")); v.put(f.name() + "En", acc.getPropertyValue(f.name() + "En")); }
            else v.put(f.name(), acc.getPropertyValue(f.name()));
        }
        v.put("id", acc.getPropertyValue("id"));
        return v;
    }

    // ------------------------------------------------------------------ screens

    @GetMapping("/manage/{key}")
    public String list(@PathVariable String key, @RequestParam(required = false, defaultValue = "") String q,
                       @RequestParam(required = false) Integer page, Model m) {
        Def d = def(key);
        Page<?> items = page(d, q.trim(), page == null || page < 1 ? 0 : page - 1);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object e : items.getContent()) {
            ConfigurablePropertyAccessor acc = PropertyAccessorFactory.forDirectFieldAccess(e);
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", acc.getPropertyValue("id"));
            for (String c : d.listCols()) r.put(c, cell(d, e, c));
            rows.add(r);
        }
        m.addAttribute("d", d);
        m.addAttribute("items", items);
        m.addAttribute("rows", rows);
        m.addAttribute("q", q);
        return "admin/manage_list";
    }

    private String cell(Def d, Object e, String col) {
        ConfigurablePropertyAccessor acc = PropertyAccessorFactory.forDirectFieldAccess(e);
        if (List.of("title", "name", "designation").contains(col)) return tt.f(e, col);
        Object v = acc.getPropertyValue(col);
        if (v == null) return "";
        if (v instanceof LocalDate ld) return tt.date(ld);
        if (v instanceof LocalDateTime ldt) return tt.date(ldt);
        if (v instanceof Boolean b) return b ? tt.t("Published", "प्रकाशित") : tt.t("Hidden", "लपवले");
        if (col.equals("type")) return tt.cat("news", v.toString());
        for (Field f : d.fields()) if (f.name().equals(col) && f.list() != null) return tt.cat(f.list(), v.toString());
        return v.toString();
    }

    @GetMapping({"/manage/{key}/edit", "/manage/{key}/edit/{id}"})
    public String edit(@PathVariable String key, @PathVariable(required = false) Long id, Model m) {
        Def d = def(key);
        Object e = id == null ? create(d) : find(d, id);
        m.addAttribute("d", d);
        if (!m.containsAttribute("v")) m.addAttribute("v", values(d, e));
        m.addAttribute("entityId", id);
        m.addAttribute("isNew", id == null);
        return "admin/manage_edit";
    }

    @PostMapping({"/manage/{key}/edit", "/manage/{key}/edit/{id}"})
    @Transactional
    public String save(@PathVariable String key, @PathVariable(required = false) Long id, MultipartHttpServletRequest req, RedirectAttributes ra) {
        Def d = def(key);
        Object e = id == null ? create(d) : find(d, id);
        ConfigurablePropertyAccessor acc = PropertyAccessorFactory.forDirectFieldAccess(e);
        List<String> errors = new ArrayList<>();
        boolean mr = tt.mr();
        List<String> toDelete = new ArrayList<>();

        for (Field f : d.fields()) {
            String L = f.label(mr);
            if (f.bi()) {
                String vmr = trim(req.getParameter(f.name() + "Mr")), ven = trim(req.getParameter(f.name() + "En"));
                if ("html".equals(f.type())) { vmr = ViewHelper.clean(vmr); ven = ViewHelper.clean(ven); }
                if (f.req() && ven.isEmpty() && !vmr.isEmpty()) ven = vmr;      // English column is NOT NULL – fall back to Marathi
                if (f.req() && ven.isEmpty() && vmr.isEmpty()) errors.add(tt.t(L + " is required.", L + " आवश्यक आहे."));
                acc.setPropertyValue(f.name() + "Mr", vmr.isEmpty() ? null : vmr);
                acc.setPropertyValue(f.name() + "En", ven.isEmpty() ? ("post".equals(d.kind()) && "title".equals(f.name()) ? "" : null) : ven);
                continue;
            }
            String raw = trim(req.getParameter(f.name()));
            switch (f.type()) {
                case "checkbox" -> {
                    boolean on = req.getParameter(f.name()) != null;
                    if (f.req() && !on) errors.add(tt.t("Consent is required before publishing personal details.", "वैयक्तिक माहिती प्रसिद्ध करण्यापूर्वी संमती आवश्यक आहे."));
                    acc.setPropertyValue(f.name(), on);
                }
                case "number" -> {
                    Class<?> t = acc.getPropertyType(f.name());
                    try {
                        if (t == BigDecimal.class) acc.setPropertyValue(f.name(), raw.isEmpty() ? BigDecimal.ZERO : new BigDecimal(raw));
                        else acc.setPropertyValue(f.name(), raw.isEmpty() ? 0 : Integer.parseInt(raw));
                    } catch (NumberFormatException ex) { errors.add(tt.t(L + ": enter a number.", L + ": संख्या टाका.")); }
                }
                case "date" -> {
                    LocalDate ld = null;
                    if (raw.matches("\\d{4}-\\d{2}-\\d{2}")) ld = LocalDate.parse(raw);
                    if (f.req() && ld == null) errors.add(tt.t(L + " is required.", L + " आवश्यक आहे."));
                    acc.setPropertyValue(f.name(), ld);
                }
                case "select" -> {
                    Map<String, String[]> list = Catalog.ALL.get(f.list());
                    acc.setPropertyValue(f.name(), list.containsKey(raw) ? raw : list.keySet().iterator().next());
                }
                case "json" -> {
                    if (!raw.isEmpty()) {
                        try { json.readTree(raw); } catch (Exception ex) { errors.add(tt.t(L + ": invalid JSON.", L + ": अवैध JSON.")); }
                    }
                    acc.setPropertyValue(f.name(), raw.isEmpty() ? null : raw);
                }
                case "template" -> acc.setPropertyValue(f.name(), raw.isEmpty() ? null : ViewHelper.clean(raw));
                case "image", "file" -> {
                    MultipartFile mf = req.getFile(f.name());
                    String current = (String) acc.getPropertyValue(f.name());
                    try {
                        StorageService.Stored s = storage.storePublic(mf, "image".equals(f.type()) ? StorageService.IMAGES : StorageService.PDF_OR_IMAGE, key, null);
                        if (s != null) { if (current != null) toDelete.add(current); acc.setPropertyValue(f.name(), s.path()); }
                        else if (req.getParameter(f.name() + "_remove") != null) { if (current != null) toDelete.add(current); acc.setPropertyValue(f.name(), null); }
                        else if (f.req() && (current == null || current.isBlank())) errors.add(tt.t(L + " is required.", L + " आवश्यक आहे."));
                    } catch (StorageService.UploadException ex) { errors.add(L + ": " + ex.getMessage()); }
                }
                default -> {
                    int max = List.of("linkUrl", "videoUrl").contains(f.name()) ? 500 : 255;
                    if (raw.length() > max) raw = raw.substring(0, max);
                    if (List.of("linkUrl", "videoUrl").contains(f.name()) && !raw.isEmpty() && !raw.matches("(?i)^https?://.*"))
                        errors.add(tt.t(L + " must start with http:// or https://", L + " http:// किंवा https:// ने सुरू व्हावी"));
                    if ("code".equals(f.name())) {
                        raw = raw.toLowerCase();
                        if (!raw.matches("[a-z0-9-]{2,30}")) errors.add(tt.t("Code: use 2–30 lowercase letters, numbers or -", "कोड: २–३० लहान इंग्रजी अक्षरे, अंक किंवा -"));
                        else {
                            Optional<DocumentType> other = docTypes.findByCode(raw);
                            if (other.isPresent() && !other.get().id.equals(id)) errors.add(tt.t("Code already used.", "हा कोड आधीच वापरला आहे."));
                        }
                    }
                    if (f.req() && raw.isEmpty()) errors.add(tt.t(L + " is required.", L + " आवश्यक आहे."));
                    acc.setPropertyValue(f.name(), raw.isEmpty() ? null : raw);
                }
            }
        }
        if (e instanceof Post p && !d.types().contains(p.type)) p.type = d.types().get(0);

        if (!errors.isEmpty()) {
            Flash.errs(ra, errors);
            ra.addFlashAttribute("v", values(d, e));
            return "redirect:/admin/manage/" + key + "/edit" + (id == null ? "" : "/" + id);
        }
        save(e);
        toDelete.forEach(storage::deletePublic);
        Flash.ok(ra, tt.t("Saved successfully.", "यशस्वीरीत्या जतन केले."));
        if (d.media() && req.getParameter("then_media") != null) return "redirect:/admin/media/" + idOf(e);
        return "redirect:/admin/manage/" + key;
    }

    @PostMapping("/manage/{key}/delete/{id}")
    @Transactional
    public String delete(@PathVariable String key, @PathVariable Long id, RedirectAttributes ra) {
        Def d = def(key);
        Object e = find(d, id);
        if (e instanceof DocumentType dt && apps.countByDocumentTypeId(dt.id) > 0) {
            Flash.err(ra, tt.t("This certificate type has applications. Unpublish it instead of deleting.", "या प्रकारासाठी अर्ज आहेत. हटवण्याऐवजी अप्रकाशित करा."));
            return "redirect:/admin/manage/" + key;
        }
        ConfigurablePropertyAccessor acc = PropertyAccessorFactory.forDirectFieldAccess(e);
        for (String c : List.of("image", "file", "photo", "formFile"))
            if (acc.isReadableProperty(c) && acc.getPropertyValue(c) != null) storage.deletePublic((String) acc.getPropertyValue(c));
        switch (d.kind()) {
            case "post" -> {
                media.findByPostIdOrderByIdAsc(id).forEach(md -> { if (!"youtube".equals(md.kind)) storage.deletePublic(md.path); });
                media.deleteByPostId(id);
                posts.deleteById(id);
            }
            case "member" -> members.deleteById(id);
            case "birthday" -> birthdays.deleteById(id);
            default -> docTypes.deleteById(id);
        }
        Flash.ok(ra, tt.t("Deleted.", "हटवले."));
        return "redirect:/admin/manage/" + key;
    }

    // ------------------------------------------------------------------ album photos & videos

    private Post mediaPost(Long id) {
        return posts.findById(id).filter(p -> List.of("gallery", "development", "place").contains(p.type)).orElseThrow(NotFoundException::new);
    }

    @GetMapping("/media/{postId}")
    public String mediaPage(@PathVariable Long postId, Model m) {
        m.addAttribute("post", mediaPost(postId));
        m.addAttribute("media", media.findByPostIdOrderByIdAsc(postId));
        return "admin/media";
    }

    @PostMapping("/media/{postId}")
    @Transactional
    public String mediaUpload(@PathVariable Long postId, MultipartHttpServletRequest req, RedirectAttributes ra) {
        mediaPost(postId);
        int n = 0;
        for (MultipartFile f : req.getFiles("photos")) {
            try {
                StorageService.Stored s = storage.storePublic(f, StorageService.IMAGES, "gallery", 10);
                if (s != null) { Media md = new Media(); md.postId = postId; md.kind = "image"; md.path = s.path(); media.save(md); n++; }
            } catch (StorageService.UploadException ex) { Flash.err(ra, f.getOriginalFilename() + ": " + ex.getMessage()); }
        }
        for (MultipartFile f : req.getFiles("videos")) {
            try {
                StorageService.Stored s = storage.storePublic(f, StorageService.VIDEOS, "videos", 100);
                if (s != null) { Media md = new Media(); md.postId = postId; md.kind = "video"; md.path = s.path(); media.save(md); n++; }
            } catch (StorageService.UploadException ex) { Flash.err(ra, f.getOriginalFilename() + ": " + ex.getMessage()); }
        }
        String yt = trim(req.getParameter("youtube"));
        if (!yt.isEmpty()) {
            if (tt.youtube(yt) != null) { Media md = new Media(); md.postId = postId; md.kind = "youtube"; md.path = yt; media.save(md); n++; }
            else Flash.err(ra, tt.t("Not a valid YouTube link.", "वैध YouTube लिंक नाही."));
        }
        if (n > 0) Flash.ok(ra, tt.t(n + " item(s) added.", n + " फाइल जोडल्या."));
        return "redirect:/admin/media/" + postId;
    }

    @PostMapping("/media/delete/{id}")
    @Transactional
    public String mediaDelete(@PathVariable Long id, RedirectAttributes ra) {
        Media md = media.findById(id).orElseThrow(NotFoundException::new);
        if (!"youtube".equals(md.kind)) storage.deletePublic(md.path);
        media.delete(md);
        Flash.ok(ra, tt.t("Removed.", "काढले."));
        return "redirect:/admin/media/" + md.postId;
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }
}
