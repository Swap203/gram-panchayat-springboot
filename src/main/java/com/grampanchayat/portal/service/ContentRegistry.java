package com.grampanchayat.portal.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Describes every editable website section once. The generic admin screens (list / add / edit / delete)
 * are driven entirely from these definitions – add a field here and it appears in the admin form.
 */
@Component("content")
public class ContentRegistry {

    /** type: text | textarea | html | date | number | select | checkbox | image | file | json | template */
    public record Field(String name, String en, String mr, String type, boolean bi, boolean req, String list, String helpEn, String helpMr) {
        public String label(boolean marathi) { return marathi ? mr : en; }
        public String help(boolean marathi) { return marathi ? helpMr : helpEn; }
    }

    /** kind: post | member | birthday | doctype */
    public record Def(String key, String en, String mr, String icon, String kind, List<String> types,
                      List<Field> fields, List<String> listCols, List<String> roles, boolean media) {
        public String label(boolean marathi) { return marathi ? mr : en; }
    }

    private final Map<String, Def> defs = new LinkedHashMap<>();

    // ---- small builders
    private static Field f(String n, String en, String mr, String type) { return new Field(n, en, mr, type, false, false, null, null, null); }
    private static Field req(String n, String en, String mr, String type) { return new Field(n, en, mr, type, false, true, null, null, null); }
    private static Field bi(String n, String en, String mr, String type, boolean req) { return new Field(n, en, mr, type, true, req, null, null, null); }
    private static Field sel(String n, String en, String mr, String list) { return new Field(n, en, mr, "select", false, false, list, null, null); }
    private static Field help(Field x, String en, String mr) { return new Field(x.name(), x.en(), x.mr(), x.type(), x.bi(), x.req(), x.list(), en, mr); }

    private static final Field TITLE = bi("title", "Title", "शीर्षक", "text", true);
    private static final Field BODY = bi("body", "Description", "माहिती", "html", false);
    private static final Field IMAGE = f("image", "Image", "प्रतिमा", "image");
    private static final Field ACTIVE = f("active", "Published", "प्रकाशित", "checkbox");
    private static final Field SORT = f("sortOrder", "Display order (smaller first)", "क्रम (लहान आधी)", "number");
    private static final Field IMPORTANT = f("isImportant", "Mark as important (shown in ticker)", "महत्त्वाचे (सूचना पट्टीत दाखवा)", "checkbox");
    private static final List<String> ALL_STAFF = List.of("admin", "officer", "operator");

    private void add(String key, String en, String mr, String icon, String kind, List<String> types, List<String> listCols,
                     List<String> roles, boolean media, Field... fields) {
        defs.put(key, new Def(key, en, mr, icon, kind, types, new ArrayList<>(List.of(fields)), listCols, roles, media));
    }

    public ContentRegistry() {
        add("notices", "Notices & News", "सूचना व बातम्या", "📢", "post", List.of("notice", "news"), List.of("title", "type", "createdAt", "active"), ALL_STAFF, false,
                sel("type", "Type", "प्रकार", "news"), TITLE, BODY, IMAGE, f("file", "Attachment (PDF)", "जोडपत्र (PDF)", "file"),
                f("linkUrl", "External link", "बाह्य लिंक", "text"), IMPORTANT, ACTIVE);
        add("events", "Events & Announcements", "कार्यक्रम व घोषणा", "📅", "post", List.of("event"), List.of("title", "eventDate", "category", "active"), ALL_STAFF, false,
                sel("category", "Announcement type", "घोषणेचा प्रकार", "event"), TITLE, BODY,
                req("eventDate", "Event date", "दिनांक", "date"), f("eventTime", "Time (e.g. 10:00 AM)", "वेळ (उदा. सकाळी १०)", "text"),
                f("endDate", "End date (if multi-day)", "शेवटचा दिनांक (अनेक दिवस असल्यास)", "date"), f("location", "Location", "ठिकाण", "text"),
                f("contactName", "Organizer", "आयोजक", "text"), f("contactPhone", "Contact number", "संपर्क क्रमांक", "text"),
                f("linkUrl", "Registration link (if any)", "नोंदणी लिंक (असल्यास)", "text"), f("image", "Banner / photo", "बॅनर / फोटो", "image"), IMPORTANT, ACTIVE);
        add("gallery", "Gallery Albums", "गॅलरी अल्बम", "🖼️", "post", List.of("gallery"), List.of("title", "category", "eventDate", "active"), ALL_STAFF, true,
                sel("category", "Gallery category", "गॅलरी प्रकार", "gallery"), bi("title", "Event name", "कार्यक्रमाचे नाव", "text", true),
                f("eventDate", "Event date", "दिनांक", "date"), f("location", "Location", "ठिकाण", "text"), BODY,
                f("image", "Cover photo (optional – first photo is used otherwise)", "मुखपृष्ठ फोटो (ऐच्छिक)", "image"),
                f("videoUrl", "YouTube link (optional)", "YouTube लिंक (ऐच्छिक)", "text"), ACTIVE);
        add("schemes", "Government Schemes", "शासकीय योजना", "🏛️", "post", List.of("scheme"), List.of("title", "endDate", "active"), ALL_STAFF, false,
                bi("title", "Scheme name", "योजनेचे नाव", "text", true),
                help(bi("body", "Benefits, eligibility, documents & how to apply", "लाभ, पात्रता, कागदपत्रे व अर्ज प्रक्रिया", "html", false),
                        "Use headings: Benefits / Eligibility / Required documents / Application process", "शीर्षके वापरा: लाभ / पात्रता / आवश्यक कागदपत्रे / अर्ज प्रक्रिया"),
                f("linkUrl", "Official application link", "अधिकृत अर्ज लिंक", "text"), f("endDate", "Last date (if any)", "शेवटची तारीख (असल्यास)", "date"),
                f("file", "Form / GR (PDF)", "अर्ज / शासन निर्णय (PDF)", "file"), IMAGE, IMPORTANT, SORT, ACTIVE);
        add("development", "Development Works", "विकास कामे", "🏗️", "post", List.of("development"), List.of("title", "category", "eventDate", "active"), ALL_STAFF, true,
                sel("category", "Work status", "कामाची स्थिती", "dev"), bi("title", "Work name", "कामाचे नाव", "text", true), BODY,
                f("location", "Location / ward", "ठिकाण / प्रभाग", "text"), f("contactName", "Fund / scheme", "निधी / योजना", "text"),
                f("contactPhone", "Sanctioned cost (₹)", "मंजूर रक्कम (₹)", "text"), f("eventDate", "Start date", "सुरुवात दिनांक", "date"),
                f("endDate", "Completion date", "पूर्णत्व दिनांक", "date"), IMAGE, SORT, ACTIVE);
        add("documents", "Public Documents", "सार्वजनिक दस्तऐवज", "📄", "post", List.of("document"), List.of("title", "category", "eventDate", "active"), ALL_STAFF, false,
                sel("category", "Document type", "दस्तऐवज प्रकार", "doc"), TITLE, f("eventDate", "Document date", "दस्तऐवज दिनांक", "date"),
                f("file", "File (PDF)", "फाइल (PDF)", "file"), f("linkUrl", "Or external link", "किंवा बाह्य लिंक", "text"), BODY, ACTIVE);
        add("ads", "Advertisement Board", "जाहिरात फलक", "📣", "post", List.of("ad"), List.of("title", "position", "endDate", "active"), ALL_STAFF, false,
                sel("category", "Advertisement category", "जाहिरात प्रकार", "ad"), sel("position", "Display position", "दाखवण्याची जागा", "adPosition"), TITLE, BODY,
                f("image", "Advertisement image / banner", "जाहिरात प्रतिमा / बॅनर", "image"), f("contactName", "Advertiser name", "जाहिरातदाराचे नाव", "text"),
                f("contactPhone", "Contact number", "संपर्क क्रमांक", "text"), f("linkUrl", "Website / map link", "वेबसाइट / नकाशा लिंक", "text"),
                f("eventDate", "Start date", "सुरुवात दिनांक", "date"), f("endDate", "End date", "शेवटचा दिनांक", "date"), SORT, ACTIVE);
        add("slides", "Home Slider", "मुख्यपृष्ठ स्लाइडर", "🎞️", "post", List.of("slide"), List.of("title", "sortOrder", "active"), ALL_STAFF, false,
                req("image", "Slide image (wide, 1600×700 recommended)", "स्लाइड प्रतिमा (रुंद, १६००×७०० सुचवलेले)", "image"), TITLE,
                bi("body", "Sub-title", "उपशीर्षक", "textarea", false), f("linkUrl", "Button link (optional)", "बटण लिंक (ऐच्छिक)", "text"), SORT, ACTIVE);
        add("places", "Important Places", "महत्त्वाची ठिकाणे", "🛕", "post", List.of("place"), List.of("title", "category", "active"), ALL_STAFF, true,
                sel("category", "Place type", "ठिकाणाचा प्रकार", "place"), TITLE, BODY, IMAGE, f("location", "Location", "ठिकाण", "text"), SORT, ACTIVE);
        add("facilities", "Facilities (water, roads, schools, health…)", "सुविधा (पाणी, रस्ते, शाळा, आरोग्य…)", "🚰", "post", List.of("facility"), List.of("title", "category", "active"), ALL_STAFF, false,
                sel("category", "Facility group", "सुविधा गट", "facility"), TITLE, BODY, IMAGE, SORT, ACTIVE);
        add("members", "Panchayat Members & Staff", "पंचायत सदस्य व कर्मचारी", "👥", "member", List.of(), List.of("name", "designation", "memberType", "ward", "active"), List.of("admin"), false,
                sel("memberType", "Group", "गट", "memberType"), bi("name", "Name", "नाव", "text", true),
                bi("designation", "Designation (e.g. Sarpanch, Gram Sevak, Member)", "पद (उदा. सरपंच, ग्रामसेवक, सदस्य)", "text", false),
                f("ward", "Ward no.", "प्रभाग क्र.", "text"), f("phone", "Phone", "फोन", "text"), f("email", "E-mail", "ई-मेल", "text"),
                f("photo", "Photo", "फोटो", "image"), bi("responsibilities", "Responsibilities", "जबाबदाऱ्या", "textarea", false), SORT, ACTIVE);
        add("birthdays", "Birthday Board", "वाढदिवस फलक", "🎂", "birthday", List.of(), List.of("name", "dob", "ward", "active"), ALL_STAFF, false,
                bi("name", "Full name", "पूर्ण नाव", "text", true), req("dob", "Date of birth", "जन्म दिनांक", "date"),
                f("photo", "Photo", "फोटो", "image"), f("ward", "Village / ward", "गाव / प्रभाग", "text"),
                f("phone", "Contact (optional, not shown publicly)", "संपर्क (ऐच्छिक, सार्वजनिक दिसणार नाही)", "text"),
                bi("message", "Birthday message", "शुभेच्छा संदेश", "text", false),
                req("consent", "Consent received to publish name & photo", "नाव व फोटो प्रसिद्ध करण्यास संमती मिळाली", "checkbox"), ACTIVE);
        add("doctypes", "Certificate Types & Templates", "दाखले प्रकार व नमुने", "📜", "doctype", List.of(), List.of("name", "code", "fee", "active"), List.of("admin"), false,
                req("code", "Code (letters, used in URL & certificate no.)", "कोड (अक्षरे, URL व दाखला क्रमांकासाठी)", "text"),
                bi("name", "Document name", "दस्तऐवजाचे नाव", "text", true), bi("desc", "Description", "माहिती", "textarea", false),
                bi("eligibility", "Eligibility criteria", "पात्रता", "textarea", false),
                bi("requiredDocs", "Required supporting documents (one per line)", "आवश्यक कागदपत्रे (प्रत्येक ओळीत एक)", "textarea", false),
                bi("rules", "Rules & conditions", "नियम व अटी", "textarea", false), f("fee", "Fee (₹, 0 = free)", "शुल्क (₹, ० = निःशुल्क)", "number"),
                f("processingDays", "Processing time (days)", "कालावधी (दिवस)", "number"), bi("authority", "Approval authority", "मंजूरी अधिकारी", "text", false),
                f("aadhaarRequired", "Aadhaar legally required for this document", "या दस्तऐवजासाठी आधार कायद्याने आवश्यक", "checkbox"),
                help(f("extraFields", "Extra form fields (JSON)", "अतिरिक्त अर्ज रकाने (JSON)", "json"),
                        "[{\"key\":\"child_name\",\"en\":\"Child name\",\"mr\":\"बाळाचे नाव\",\"type\":\"text|date|textarea\",\"required\":true}] – use {{key}} in templates",
                        "[{\"key\":\"child_name\",\"en\":\"Child name\",\"mr\":\"बाळाचे नाव\",\"type\":\"text|date|textarea\",\"required\":true}] – नमुन्यात {{key}} वापरा"),
                f("templateMr", "Certificate template – Marathi (HTML)", "दाखला नमुना – मराठी (HTML)", "template"),
                f("templateEn", "Certificate template – English (HTML)", "दाखला नमुना – इंग्रजी (HTML)", "template"),
                f("formFile", "Printable application form (PDF)", "छापील अर्ज नमुना (PDF)", "file"), SORT, ACTIVE);
    }

    public Map<String, Def> all() { return defs; }
    public Def get(String key) { return defs.get(key); }
}
