package com.grampanchayat.portal.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.grampanchayat.portal.model.*;
import com.grampanchayat.portal.repo.*;
import com.grampanchayat.portal.service.SettingsService;
import com.grampanchayat.portal.service.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.Map;

/**
 * First-run setup: default settings, the 14 certificate types with Marathi/English templates,
 * the first administrator and (optionally) demo content. Runs only when the users table is empty.
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppProperties props;
    private final ObjectMapper json;
    private final SettingsService settings;
    private final UserRepo users;
    private final DocumentTypeRepo docTypes;
    private final PostRepo posts;
    private final MediaRepo media;
    private final MemberRepo members;
    private final BirthdayRepo birthdays;
    private final PasswordEncoder encoder;
    private final StorageService storage;

    public DataSeeder(AppProperties props, ObjectMapper json, SettingsService settings, UserRepo users, DocumentTypeRepo docTypes,
                      PostRepo posts, MediaRepo media, MemberRepo members, BirthdayRepo birthdays, PasswordEncoder encoder, StorageService storage) {
        this.props = props; this.json = json; this.settings = settings; this.users = users; this.docTypes = docTypes;
        this.posts = posts; this.media = media; this.members = members; this.birthdays = birthdays; this.encoder = encoder; this.storage = storage;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (users.count() > 0) return;
        String vmr = blank(props.villageMr()) ? "आदर्शगाव" : props.villageMr();
        String ven = blank(props.villageEn()) ? "Adarshgaon" : props.villageEn();

        JsonNode base = read("seed/base.json", vmr, ven);
        Iterator<Map.Entry<String, JsonNode>> it = base.get("settings").fields();
        while (it.hasNext()) {
            var e = it.next();
            settings.saveIfAbsent(e.getKey(), e.getValue().isNull() ? "" : e.getValue().asText());
        }
        String code = ven.replaceAll("[^A-Za-z]", "");
        settings.save("gp_code", code.isEmpty() ? "GP" : code.substring(0, Math.min(3, code.length())).toUpperCase());

        if (docTypes.count() == 0) {
            for (JsonNode n : base.get("documentTypes")) {
                DocumentType d = json.treeToValue(n, DocumentType.class);
                if (d.fee == null) d.fee = BigDecimal.ZERO;
                docTypes.save(d);
            }
        }

        User admin = new User();
        admin.username = blank(props.adminUsername()) ? "admin" : props.adminUsername().trim().toLowerCase();
        admin.passwordHash = encoder.encode(blank(props.adminPassword()) ? "Admin@12345" : props.adminPassword());
        admin.fullName = "Administrator";
        admin.designation = "Gram Sevak";
        admin.role = "admin";
        admin.mustChangePassword = true;
        users.save(admin);
        log.warn("Created administrator '{}'. You will be asked to change the password at first login.", admin.username);

        if (props.seedDemo()) seedDemo(vmr, ven);
        settings.reload();
    }

    private void seedDemo(String vmr, String ven) throws Exception {
        for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath:seed/demo/*.svg")) {
            try (InputStream in = r.getInputStream()) { storage.copyResourceToPublic(in, "demo/" + r.getFilename()); }
        }
        JsonNode demo = read("seed/demo.json", vmr, ven);
        LocalDate today = LocalDate.now();
        for (JsonNode n : demo.get("posts")) {
            Post p = new Post();
            p.type = n.path("type").asText();
            p.titleEn = n.path("titleEn").asText(""); p.titleMr = text(n, "titleMr");
            p.bodyEn = text(n, "bodyEn"); p.bodyMr = text(n, "bodyMr");
            p.image = text(n, "image"); p.file = text(n, "file"); p.videoUrl = text(n, "videoUrl"); p.linkUrl = text(n, "linkUrl");
            p.eventTime = text(n, "eventTime"); p.location = text(n, "location"); p.category = text(n, "category");
            p.contactName = text(n, "contactName"); p.contactPhone = text(n, "contactPhone"); p.position = text(n, "position");
            p.isImportant = n.path("isImportant").asBoolean(false); p.active = n.path("active").asBoolean(true); p.sortOrder = n.path("sortOrder").asInt(0);
            if (n.hasNonNull("eventDateOffset")) p.eventDate = today.plusDays(n.get("eventDateOffset").asLong());
            if (n.hasNonNull("endDateOffset")) p.endDate = today.plusDays(n.get("endDateOffset").asLong());
            p.createdAt = LocalDateTime.now();
            posts.save(p);
            for (JsonNode m : n.path("media")) {
                Media md = new Media();
                md.postId = p.id; md.kind = "image"; md.path = m.asText();
                media.save(md);
            }
        }
        for (JsonNode n : demo.get("members")) members.save(json.treeToValue(n, Member.class));
        for (JsonNode n : demo.get("birthdays")) {
            Birthday b = new Birthday();
            b.nameEn = n.path("nameEn").asText(); b.nameMr = text(n, "nameMr"); b.ward = text(n, "ward");
            LocalDate d = today.plusDays(n.path("inDays").asLong(0));
            b.dob = d.withYear(n.path("birthYear").asInt(1990));
            b.consent = true; b.active = true;
            birthdays.save(b);
        }
    }

    private JsonNode read(String path, String vmr, String ven) throws Exception {
        try (InputStream in = new org.springframework.core.io.ClassPathResource(path).getInputStream()) {
            String s = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("{VILLAGE_MR}", vmr).replace("{VILLAGE_EN}", ven);
            return json.readTree(s);
        }
    }
    private static String text(JsonNode n, String k) { return n.hasNonNull(k) ? n.get(k).asText() : null; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
