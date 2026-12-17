package com.grampanchayat.portal.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Messages shown once after a redirect: success / error / warning. */
public final class Flash {
    private Flash() {}

    @SuppressWarnings("unchecked")
    private static void add(RedirectAttributes ra, String type, String msg) {
        Map<String, ?> m = ra.getFlashAttributes();
        List<String[]> list = (List<String[]>) m.get("flash");
        if (list == null) { list = new ArrayList<>(); ra.addFlashAttribute("flash", list); }
        list.add(new String[]{type, msg});
    }
    public static void ok(RedirectAttributes ra, String msg) { add(ra, "success", msg); }
    public static void err(RedirectAttributes ra, String msg) { add(ra, "error", msg); }
    public static void warn(RedirectAttributes ra, String msg) { add(ra, "warning", msg); }
    public static void errs(RedirectAttributes ra, List<String> msgs) { msgs.forEach(m -> err(ra, m)); }
}
