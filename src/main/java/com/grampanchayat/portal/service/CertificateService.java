package com.grampanchayat.portal.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.grampanchayat.portal.model.Application;
import com.grampanchayat.portal.model.Certificate;
import com.grampanchayat.portal.model.DocumentType;
import com.grampanchayat.portal.repo.CertificateRepo;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fills certificate templates, numbers certificates and draws verification QR codes. */
@Service
public class CertificateService {
    private static final Pattern PH = Pattern.compile("\\{\\{\\s*(\\w+)\\s*}}");
    private static final String ABC = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SettingsService settings;
    private final CertificateRepo certs;
    private final ViewHelper tt;
    private final SecureRandom rnd = new SecureRandom();

    public CertificateService(SettingsService settings, CertificateRepo certs, ViewHelper tt) {
        this.settings = settings; this.certs = certs; this.tt = tt;
    }

    public Map<String, String> placeholders(Application a, DocumentType dt, String certNo, LocalDateTime issuedAt, String lng) {
        Map<String, String> v = new HashMap<>();
        v.put("gp_name", settings.in("gp_name", lng));
        v.put("village", a.village != null && !a.village.isBlank() ? a.village : settings.in("village_name", lng));
        v.put("taluka", settings.in("taluka", lng));
        v.put("district", settings.in("district", lng));
        v.put("state", "mr".equals(lng) ? "महाराष्ट्र" : "Maharashtra");
        v.put("full_name", a.fullName); v.put("relative_name", a.relativeName); v.put("address", a.address);
        v.put("ward", a.ward); v.put("mobile", a.mobile); v.put("purpose", a.purpose); v.put("app_no", a.appNo);
        v.put("aadhaar", a.aadhaarMasked); v.put("cert_no", certNo);
        v.put("issue_date", issuedAt.format(DMY)); v.put("year", String.valueOf(issuedAt.getYear()));
        v.put("document_name", "mr".equals(lng) && dt.nameMr != null ? dt.nameMr : dt.nameEn);
        tt.extraData(a.extraData).forEach((k, val) -> {
            if (val != null && val.matches("\\d{4}-\\d{2}-\\d{2}")) {
                try { val = LocalDate.parse(val).format(DMY); } catch (Exception ignored) { }
            }
            v.put(k, val);
        });
        return v;
    }

    public String fill(String template, Map<String, String> values) {
        String tpl = ViewHelper.clean(template == null ? "" : template);
        Matcher m = PH.matcher(tpl);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String val = values.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement("<b>" + HtmlUtils.htmlEscape(val == null ? "" : val) + "</b>"));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public synchronized String nextCertNo(DocumentType dt) {
        String fmt = settings.get("cert_number_format", "{GP}/{CODE}/{YEAR}/{SEQ}");
        int year = LocalDate.now().getYear();
        long n = certs.countForTypeSince(dt.id, LocalDate.of(year, 1, 1).atStartOfDay());
        String no;
        do {
            n++;
            no = fmt.replace("{GP}", settings.get("gp_code", "GP").toUpperCase())
                    .replace("{CODE}", dt.code.toUpperCase())
                    .replace("{YEAR}", String.valueOf(year))
                    .replace("{SEQ}", String.format("%04d", n));
        } while (certs.existsByCertNo(no));
        return no;
    }

    public String newVerifyCode() {
        String c;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(ABC.charAt(rnd.nextInt(ABC.length())));
            c = sb.toString();
        } while (certs.existsByVerifyCode(c));
        return c;
    }

    public String body(Certificate c, String lng) {
        String b = "en".equals(lng) ? c.bodyEn : c.bodyMr;
        return b == null || b.isBlank() ? ("en".equals(lng) ? c.bodyMr : c.bodyEn) : b;
    }

    /** QR code as a data: URI PNG, embeddable in <img src>. */
    public String qrDataUri(String text) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 220, 220,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 0));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(m, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return "";
        }
    }
}
