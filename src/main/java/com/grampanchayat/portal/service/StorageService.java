package com.grampanchayat.portal.service;

import com.grampanchayat.portal.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Map;

/**
 * Stores uploads after checking the real file type from its first bytes (not the name).
 * Public files go to app.upload-dir (served at /uploads/**); applicant documents go to app.private-dir.
 */
@Service
public class StorageService {
    public static final Map<String, String> IMAGES = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp", "image/gif", "gif");
    public static final Map<String, String> DOCS = Map.of("application/pdf", "pdf", "image/jpeg", "jpg", "image/png", "png");
    public static final Map<String, String> PDF_OR_IMAGE = Map.of("application/pdf", "pdf", "image/jpeg", "jpg", "image/png", "png", "image/webp", "webp", "image/gif", "gif");
    public static final Map<String, String> VIDEOS = Map.of("video/mp4", "mp4", "video/webm", "webm");

    public static class UploadException extends RuntimeException {
        public UploadException(String m) { super(m); }
    }

    public record Stored(String path, String mime, long size, String originalName) {}

    private final Path publicRoot;
    private final Path privateRoot;
    private final int maxMb;
    private final ViewHelper tt;
    private final SecureRandom rnd = new SecureRandom();

    public StorageService(AppProperties props, ViewHelper tt) throws IOException {
        this.publicRoot = Paths.get(props.uploadDir()).toAbsolutePath().normalize();
        this.privateRoot = Paths.get(props.privateDir()).toAbsolutePath().normalize();
        this.maxMb = props.uploadMaxMb() > 0 ? props.uploadMaxMb() : 5;
        this.tt = tt;
        Files.createDirectories(publicRoot);
        Files.createDirectories(privateRoot);
    }

    public Path publicRoot() { return publicRoot; }

    public Stored storePublic(MultipartFile f, Map<String, String> allowed, String sub, Integer limitMb) {
        return store(f, allowed, publicRoot, sub, limitMb);
    }
    public Stored storePrivate(MultipartFile f, Map<String, String> allowed, String sub) {
        return store(f, allowed, privateRoot, sub, null);
    }

    private Stored store(MultipartFile f, Map<String, String> allowed, Path root, String sub, Integer limitMb) {
        if (f == null || f.isEmpty()) return null;
        long max = (long) (limitMb != null ? limitMb : maxMb) * 1024 * 1024;
        if (f.getSize() > max) throw new UploadException(tt.msg("upload_too_large", max / 1048576));
        try {
            byte[] head = new byte[16];
            int n;
            try (InputStream in = f.getInputStream()) { n = in.readNBytes(head, 0, 16); }
            String mime = sniff(head, n);
            if (mime == null || !allowed.containsKey(mime)) throw new UploadException(tt.msg("upload_bad_type"));
            LocalDate d = LocalDate.now();
            String rel = sub + "/" + d.getYear() + "/" + String.format("%02d", d.getMonthValue());
            Path dir = root.resolve(rel).normalize();
            Files.createDirectories(dir);
            byte[] name = new byte[12];
            rnd.nextBytes(name);
            String file = HexFormat.of().formatHex(name) + "." + allowed.get(mime);
            Path target = dir.resolve(file);
            try (InputStream in = f.getInputStream()) { Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING); }
            String orig = f.getOriginalFilename() == null ? file : Paths.get(f.getOriginalFilename()).getFileName().toString();
            return new Stored(rel + "/" + file, mime, f.getSize(), orig.length() > 200 ? orig.substring(0, 200) : orig);
        } catch (IOException e) {
            throw new UploadException(tt.msg("upload_failed"));
        }
    }

    /** Detects file type from magic bytes. */
    static String sniff(byte[] b, int n) {
        if (n >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') return "application/pdf";
        if (n >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (n >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (n >= 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return "image/gif";
        if (n >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        if (n >= 8 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') return "video/mp4";
        if (n >= 4 && (b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) return "video/webm";
        return null;
    }

    public void deletePublic(String rel) {
        if (rel == null || rel.isBlank()) return;
        try {
            Path p = publicRoot.resolve(rel).normalize();
            if (p.startsWith(publicRoot)) Files.deleteIfExists(p);
        } catch (IOException ignored) { }
    }

    public void deletePrivate(String rel) {
        if (rel == null || rel.isBlank()) return;
        try {
            Path p = privateRoot.resolve(rel).normalize();
            if (p.startsWith(privateRoot)) Files.deleteIfExists(p);
        } catch (IOException ignored) { }
    }

    /** Resolves a private file safely, or null if outside the private folder / missing. */
    public Path privateFile(String rel) {
        Path p = privateRoot.resolve(rel).normalize();
        return p.startsWith(privateRoot) && Files.isRegularFile(p) ? p : null;
    }

    public void copyResourceToPublic(InputStream in, String rel) throws IOException {
        Path p = publicRoot.resolve(rel).normalize();
        if (!p.startsWith(publicRoot)) return;
        Files.createDirectories(p.getParent());
        Files.copy(in, p, StandardCopyOption.REPLACE_EXISTING);
    }
}
