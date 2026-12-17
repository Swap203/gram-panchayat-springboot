package com.grampanchayat.portal.service;

import com.grampanchayat.portal.model.Birthday;
import com.grampanchayat.portal.model.Member;
import com.grampanchayat.portal.model.Post;
import com.grampanchayat.portal.repo.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Read-side queries shared by controllers and templates (${@site...}). */
@Service("site")
public class SiteService {
    private final PostRepo posts;
    private final MediaRepo media;
    private final MemberRepo members;
    private final BirthdayRepo birthdays;

    public SiteService(PostRepo posts, MediaRepo media, MemberRepo members, BirthdayRepo birthdays) {
        this.posts = posts; this.media = media; this.members = members; this.birthdays = birthdays;
    }

    public String url(String rel) { return rel == null || rel.isBlank() ? "" : "/uploads/" + rel; }

    /** Cover image URL: the post's own image, else its first gallery photo. */
    public String cover(Post p) {
        if (p == null) return "";
        if (p.image != null && !p.image.isBlank()) return url(p.image);
        return media.findFirstByPostIdAndKindOrderByIdAsc(p.id, "image").map(m -> url(m.path)).orElse("");
    }
    public long mediaCount(Long postId) { return media.countByPostId(postId); }

    public List<Post> latest(List<String> types, int n) { return posts.latest(types, PageRequest.of(0, n)); }
    public List<Post> upcomingEvents(int n) { return posts.upcomingEvents(LocalDate.now(), PageRequest.of(0, n)); }
    public List<Post> ads(String position) { return posts.activeAds(LocalDate.now(), position == null ? "" : position); }
    public List<Member> members(String type) { return members.findByMemberTypeAndActiveTrueOrderBySortOrderAscIdAsc(type); }

    /** Birthdays whose next occurrence is between fromDays and toDays from today (consent given only). */
    public List<Birthday> birthdaysBetween(int fromDays, int toDays) {
        LocalDate today = LocalDate.now();
        List<Birthday> out = new ArrayList<>();
        for (Birthday b : birthdays.findByActiveTrueAndConsentTrue()) {
            MonthDay md = MonthDay.from(b.dob);
            LocalDate next = md.isValidYear(today.getYear()) ? md.atYear(today.getYear()) : LocalDate.of(today.getYear(), 2, 28);
            if (next.isBefore(today)) {
                int y = today.getYear() + 1;
                next = md.isValidYear(y) ? md.atYear(y) : LocalDate.of(y, 2, 28);
            }
            int diff = (int) ChronoUnit.DAYS.between(today, next);
            if (diff >= fromDays && diff <= toDays) { b.inDays = diff; b.nextDate = next; out.add(b); }
        }
        out.sort(Comparator.comparingInt(b -> b.inDays));
        return out;
    }
}
