package com.grampanchayat.portal.web;

import com.grampanchayat.portal.model.Message;
import com.grampanchayat.portal.model.Post;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Controller
public class PublicController {
    private final PostRepo posts;
    private final MediaRepo media;
    private final DocumentTypeRepo docTypes;
    private final MessageRepo messages;
    private final SiteService site;
    private final ThemeService theme;
    private final CaptchaService captcha;
    private final ViewHelper tt;

    public PublicController(PostRepo posts, MediaRepo media, DocumentTypeRepo docTypes, MessageRepo messages, SiteService site,
                            ThemeService theme, CaptchaService captcha, ViewHelper tt) {
        this.posts = posts; this.media = media; this.docTypes = docTypes; this.messages = messages;
        this.site = site; this.theme = theme; this.captcha = captcha; this.tt = tt;
    }

    private static int page(Integer p) { return p == null || p < 1 ? 0 : p - 1; }

    @GetMapping("/")
    public String home(Model m) {
        Map<String, Boolean> s = theme.homeSections();
        m.addAttribute("sections", s);
        if (s.get("hero")) m.addAttribute("slides", posts.ordered("slide", PageRequest.of(0, 6)));
        if (s.get("ticker")) m.addAttribute("ticker", posts.important(List.of("notice", "news", "event"), PageRequest.of(0, 6)));
        if (s.get("services")) m.addAttribute("docTypes", docTypes.findByActiveTrueOrderBySortOrderAscIdAsc().stream().limit(8).toList());
        if (s.get("officials")) {
            List<Object> people = new ArrayList<>(site.members("elected").stream().limit(2).toList());
            people.addAll(site.members("staff").stream().limit(1).toList());
            m.addAttribute("officials", people);
        }
        if (s.get("notices")) m.addAttribute("notices", site.latest(List.of("notice", "news"), 5));
        if (s.get("events")) m.addAttribute("events", site.upcomingEvents(4));
        if (s.get("birthdays")) { m.addAttribute("birthdays", site.birthdaysBetween(0, 0)); m.addAttribute("soonBirthdays", site.birthdaysBetween(1, 7)); }
        if (s.get("gallery")) m.addAttribute("gallery", posts.galleryLatest(PageRequest.of(0, 5)));
        if (s.get("schemes")) m.addAttribute("schemes", site.latest(List.of("scheme"), 3));
        if (s.get("development")) m.addAttribute("works", site.latest(List.of("development"), 3));
        if (s.get("ads")) { m.addAttribute("ads", site.ads("home").stream().limit(6).toList()); m.addAttribute("bannerAds", site.ads("banner").stream().limit(1).toList()); }
        // notices + events share one row when both are on and events come after notices
        List<String> order = new ArrayList<>(s.keySet());
        boolean combined = s.get("notices") && s.get("events") && order.indexOf("notices") < order.indexOf("events");
        m.addAttribute("eventsInNotices", combined);

        // hide sections that are switched on but have nothing to show
        Map<String, Object> d = m.asMap();
        LinkedHashMap<String, Boolean> visible = new LinkedHashMap<>();
        s.forEach((k, on) -> visible.put(k, on && switch (k) {
            case "ticker" -> notEmpty(d.get("ticker"));
            case "services" -> notEmpty(d.get("docTypes"));
            case "officials" -> notEmpty(d.get("officials"));
            case "events" -> !combined && notEmpty(d.get("events"));
            case "birthdays" -> notEmpty(d.get("birthdays")) || notEmpty(d.get("soonBirthdays"));
            case "gallery" -> notEmpty(d.get("gallery"));
            case "schemes" -> notEmpty(d.get("schemes"));
            case "development" -> notEmpty(d.get("works"));
            case "ads" -> notEmpty(d.get("ads")) || notEmpty(d.get("bannerAds"));
            default -> true;
        }));
        m.addAttribute("sections", visible);
        if (!m.containsAttribute("slides")) m.addAttribute("slides", List.of());
        return "public/home";
    }

    @GetMapping("/about")
    public String about(Model m) {
        m.addAttribute("places", posts.ordered("place", PageRequest.of(0, 100)));
        m.addAttribute("facilities", posts.ordered("facility", PageRequest.of(0, 100)));
        return "public/about";
    }

    @GetMapping("/panchayat")
    public String panchayat(Model m) {
        m.addAttribute("elected", site.members("elected"));
        m.addAttribute("staff", site.members("staff"));
        m.addAttribute("committees", site.members("committee"));
        return "public/panchayat";
    }

    @GetMapping("/gallery")
    public String gallery(@RequestParam(required = false) String cat, @RequestParam(required = false) Integer page, Model m) {
        String c = cat != null && Catalog.GALLERY.containsKey(cat) ? cat : "";
        m.addAttribute("items", posts.galleryPage(c, PageRequest.of(page(page), 12)));
        Map<String, Long> counts = new HashMap<>();
        for (Object[] r : posts.galleryCounts()) if (r[0] != null) counts.put((String) r[0], (Long) r[1]);
        m.addAttribute("counts", counts);
        m.addAttribute("cat", c);
        return "public/gallery";
    }

    @GetMapping("/gallery/{id}")
    public String galleryShow(@PathVariable Long id, Model m) {
        Post p = posts.findById(id).filter(x -> x.active && "gallery".equals(x.type)).orElseThrow(NotFoundException::new);
        m.addAttribute("post", p);
        m.addAttribute("media", media.findByPostIdOrderByIdAsc(id));
        return "public/gallery_show";
    }

    @GetMapping("/events")
    public String events(@RequestParam(required = false) String m, Model model) {
        LocalDate today = LocalDate.now();
        List<Post> ongoing = new ArrayList<>(), upcoming = new ArrayList<>(), past = new ArrayList<>();
        List<Post> all = posts.allEvents();
        for (Post e : all) {
            LocalDate start = e.eventDate != null ? e.eventDate : e.createdAt.toLocalDate();
            LocalDate end = e.endDate != null ? e.endDate : start;
            if (!start.isAfter(today) && !end.isBefore(today)) ongoing.add(e);
            else if (start.isAfter(today)) upcoming.add(e);
            else past.add(e);
        }
        Collections.reverse(upcoming);
        YearMonth ym;
        try { ym = m != null ? YearMonth.parse(m) : YearMonth.now(); } catch (Exception ex) { ym = YearMonth.now(); }
        Map<Integer, List<Post>> byDay = new HashMap<>();
        for (Post e : all) {
            if (e.eventDate == null) continue;
            LocalDate end = e.endDate != null ? e.endDate : e.eventDate;
            for (LocalDate d = e.eventDate; !d.isAfter(end) && !d.isAfter(e.eventDate.plusDays(60)); d = d.plusDays(1))
                if (YearMonth.from(d).equals(ym)) byDay.computeIfAbsent(d.getDayOfMonth(), k -> new ArrayList<>()).add(e);
        }
        model.addAttribute("ongoing", ongoing);
        model.addAttribute("upcoming", upcoming);
        model.addAttribute("past", past.stream().limit(12).toList());
        model.addAttribute("ym", ym);
        model.addAttribute("byDay", byDay);
        model.addAttribute("blanks", ym.atDay(1).getDayOfWeek().getValue() - 1);
        model.addAttribute("today", today);
        return "public/events";
    }

    private String list(String view, String titleKey, List<String> types, String catList, String cat, Integer page, int per, Model m) {
        Map<String, String[]> cats = catList == null ? null : Catalog.ALL.get(catList);
        String c = cats != null && cat != null && cats.containsKey(cat) ? cat : "";
        Page<Post> items = posts.publicList(types, c, PageRequest.of(page(page), per));
        m.addAttribute("items", items);
        m.addAttribute("cat", c);
        m.addAttribute("catList", catList);
        m.addAttribute("titleKey", titleKey);
        m.addAttribute("type", types.get(0));
        return view;
    }

    @GetMapping("/notices")
    public String notices(@RequestParam(required = false) String type, @RequestParam(required = false) Integer page, Model m) {
        List<String> types = "notice".equals(type) || "news".equals(type) ? List.of(type) : List.of("notice", "news");
        m.addAttribute("kind", types.size() == 1 ? type : "");
        return list("public/notices", "nav_notices", types, null, null, page, 10, m);
    }
    @GetMapping("/schemes")
    public String schemes(@RequestParam(required = false) Integer page, Model m) { return list("public/list_cards", "nav_schemes", List.of("scheme"), null, null, page, 12, m); }
    @GetMapping("/development")
    public String development(@RequestParam(required = false) String cat, @RequestParam(required = false) Integer page, Model m) {
        return list("public/list_cards", "nav_development", List.of("development"), "dev", cat, page, 12, m);
    }
    @GetMapping("/documents")
    public String documents(@RequestParam(required = false) String cat, @RequestParam(required = false) Integer page, Model m) {
        return list("public/documents", "nav_documents", List.of("document"), "doc", cat, page, 20, m);
    }

    @GetMapping("/ads")
    public String ads(@RequestParam(required = false) String cat, Model m) {
        m.addAttribute("ads", site.ads("").stream().filter(a -> cat == null || cat.isBlank() || cat.equals(a.category)).toList());
        m.addAttribute("cat", cat == null ? "" : cat);
        return "public/ads";
    }

    @GetMapping("/birthdays")
    public String birthdays(Model m) {
        m.addAttribute("today", site.birthdaysBetween(0, 0));
        m.addAttribute("upcoming", site.birthdaysBetween(1, 30));
        return "public/birthdays";
    }

    @GetMapping("/post/{id}")
    public String post(@PathVariable Long id, Model m) {
        Post p = posts.findById(id).filter(x -> x.active).orElseThrow(NotFoundException::new);
        if ("gallery".equals(p.type)) return "redirect:/gallery/" + id;
        m.addAttribute("post", p);
        m.addAttribute("media", media.findByPostIdOrderByIdAsc(id));
        m.addAttribute("related", posts.related(p.type, id, PageRequest.of(0, 4)));
        return "public/post";
    }

    @GetMapping("/search")
    public String search(@RequestParam(required = false, defaultValue = "") String q, Model m) {
        String s = q.trim();
        m.addAttribute("q", s);
        m.addAttribute("results", s.length() >= 2 ? posts.search(s, PageRequest.of(0, 40)) : List.of());
        m.addAttribute("services", s.length() >= 2 ? docTypes.search(s) : List.of());
        return "public/search";
    }

    @GetMapping("/contact")
    public String contact(Model m, HttpSession session) {
        m.addAttribute("captchaQ", captcha.question(session, "contact"));
        if (!m.containsAttribute("form")) m.addAttribute("form", new HashMap<String, String>());
        return "public/contact";
    }

    @PostMapping("/contact")
    public String contactPost(@RequestParam Map<String, String> form, HttpSession session, RedirectAttributes ra) {
        List<String> errors = new ArrayList<>();
        String name = form.getOrDefault("name", "").trim(), msg = form.getOrDefault("message", "").trim(), mobile = form.getOrDefault("mobile", "").trim();
        if (name.isEmpty()) errors.add(tt.msg("field_required", tt.msg("name")));
        if (msg.isEmpty()) errors.add(tt.msg("field_required", tt.msg("message")));
        if (!mobile.isEmpty() && !mobile.matches("[6-9]\\d{9}")) errors.add(tt.msg("invalid_mobile"));
        if (!captcha.check(session, "contact", form.get("captcha"))) errors.add(tt.msg("captcha_wrong"));
        if (!errors.isEmpty()) {
            Flash.errs(ra, errors);
            ra.addFlashAttribute("form", form);
            return "redirect:/contact#form";
        }
        Message x = new Message();
        String kind = form.getOrDefault("kind", "contact");
        x.kind = List.of("contact", "complaint", "suggestion").contains(kind) ? kind : "contact";
        x.name = cut(name, 150); x.mobile = mobile.isEmpty() ? null : mobile;
        x.ward = cut(form.get("ward"), 30); x.subject = cut(form.get("subject"), 255); x.message = cut(msg, 5000);
        messages.save(x);
        Flash.ok(ra, tt.msg("msg_sent"));
        return "redirect:/contact#form";
    }

    private static boolean notEmpty(Object o) { return o instanceof Collection<?> c && !c.isEmpty(); }

    static String cut(String s, int n) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        return s.length() > n ? s.substring(0, n) : s;
    }
}
