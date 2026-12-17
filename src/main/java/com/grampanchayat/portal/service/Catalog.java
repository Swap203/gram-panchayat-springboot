package com.grampanchayat.portal.service;

import java.util.LinkedHashMap;
import java.util.Map;

/** Fixed category lists: key -> {English, Marathi}. */
public final class Catalog {
    private Catalog() {}

    private static Map<String, String[]> of(String... kv) {
        Map<String, String[]> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 3) m.put(kv[i], new String[]{kv[i + 1], kv[i + 2]});
        return m;
    }

    public static final Map<String, String[]> GALLERY = of(
            "independence", "Independence Day", "स्वातंत्र्य दिन", "republic", "Republic Day", "प्रजासत्ताक दिन",
            "shivjayanti", "Shiv Jayanti", "शिवजयंती", "ganesh", "Ganesh Festival", "गणेशोत्सव",
            "navratri", "Navratri Festival", "नवरात्रोत्सव", "annual", "Village Annual Events", "गावातील वार्षिक कार्यक्रम",
            "gramsabha", "Gram Sabha Meetings", "ग्रामसभा", "development", "Development Activities", "विकास उपक्रम",
            "tree", "Tree Plantation", "वृक्षारोपण", "cleanliness", "Cleanliness Campaign", "स्वच्छता अभियान",
            "sports", "Sports Events", "क्रीडा स्पर्धा", "cultural", "Cultural Programs", "सांस्कृतिक कार्यक्रम",
            "school", "School Events", "शालेय कार्यक्रम", "awareness", "Social Awareness", "सामाजिक जनजागृती",
            "other", "Other Special Events", "इतर विशेष कार्यक्रम");

    public static final Map<String, String[]> EVENT = of(
            "gramsabha", "Gram Sabha Meeting", "ग्रामसभा", "festival", "Village Festival", "गावातील उत्सव",
            "cultural", "Cultural Program", "सांस्कृतिक कार्यक्रम", "sports", "Sports Competition", "क्रीडा स्पर्धा",
            "scheme", "Government Scheme", "शासकीय योजना", "health", "Health Camp", "आरोग्य शिबिर",
            "blood", "Blood Donation Camp", "रक्तदान शिबिर", "awareness", "Social Awareness", "सामाजिक जनजागृती",
            "govt_notice", "Government Notice", "शासकीय सूचना", "development", "Development Announcement", "विकास घोषणा");

    public static final Map<String, String[]> AD = of(
            "business", "Local Business", "स्थानिक व्यवसाय", "shop", "Shop", "दुकान", "agriculture", "Agriculture", "शेती विषयक",
            "education", "Education", "शैक्षणिक", "services", "Local Services", "स्थानिक सेवा",
            "govt", "Government Notice", "शासकीय सूचना", "awareness", "Public Awareness", "जनजागृती");

    public static final Map<String, String[]> AD_POSITION = of(
            "home", "Home page board", "मुख्यपृष्ठ फलक", "sidebar", "Strip above footer (inner pages)", "तळाजवळील पट्टी (इतर पाने)",
            "banner", "Wide banner on home page", "मुख्यपृष्ठ रुंद बॅनर");

    public static final Map<String, String[]> DOC = of(
            "budget", "Budget", "अंदाजपत्रक", "report", "Annual Report", "वार्षिक अहवाल", "gr", "Government Resolution (GR)", "शासन निर्णय (GR)",
            "tender", "Tender / Quotation", "निविदा / दरपत्रक", "notice", "Public Notice", "जाहीर सूचना",
            "minutes", "Gram Sabha Minutes", "ग्रामसभा इतिवृत्त", "funds", "Funds & Expenditure", "निधी व खर्च", "other", "Other", "इतर");

    public static final Map<String, String[]> FACILITY = of(
            "infrastructure", "Village Facility", "गाव सुविधा", "education", "Education", "शिक्षण", "health", "Health", "आरोग्य");

    public static final Map<String, String[]> PLACE = of(
            "temple", "Temple", "मंदिर", "school", "School", "शाळा", "lake", "Lake / River", "तलाव / नदी",
            "historic", "Historical place", "ऐतिहासिक ठिकाण", "public", "Public place", "सार्वजनिक ठिकाण");

    public static final Map<String, String[]> DEV_STATUS = of(
            "completed", "Completed", "पूर्ण", "ongoing", "Ongoing", "सुरू", "planned", "Planned", "प्रस्तावित");

    public static final Map<String, String[]> NEWS = of("notice", "Notice", "सूचना", "news", "News", "बातमी");

    public static final Map<String, String[]> MEMBER_TYPE = of(
            "elected", "Elected representative", "लोकनियुक्त प्रतिनिधी", "staff", "Staff", "कर्मचारी", "committee", "Committee", "समिती");

    public static final Map<String, Map<String, String[]>> ALL = Map.ofEntries(
            Map.entry("gallery", GALLERY), Map.entry("event", EVENT), Map.entry("ad", AD), Map.entry("adPosition", AD_POSITION),
            Map.entry("doc", DOC), Map.entry("facility", FACILITY), Map.entry("place", PLACE), Map.entry("dev", DEV_STATUS),
            Map.entry("news", NEWS), Map.entry("memberType", MEMBER_TYPE));
}
