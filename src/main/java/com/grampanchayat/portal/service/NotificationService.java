package com.grampanchayat.portal.service;

import com.grampanchayat.portal.config.AppProperties;
import com.grampanchayat.portal.model.Application;
import com.grampanchayat.portal.model.Notification;
import com.grampanchayat.portal.repo.NotificationRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Records every applicant notification. If app.sms.enabled=true, also calls the SMS gateway URL
 * with {mobile} and {message} replaced. Never throws.
 */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationRepo repo;
    private final AppProperties props;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public NotificationService(NotificationRepo repo, AppProperties props) { this.repo = repo; this.props = props; }

    public void notify(Application app, String message) {
        String status = "logged";
        try {
            if (props.sms() != null && props.sms().enabled() && props.sms().url() != null && !props.sms().url().isBlank()) {
                String url = props.sms().url()
                        .replace("{mobile}", URLEncoder.encode(app.mobile, StandardCharsets.UTF_8))
                        .replace("{message}", URLEncoder.encode(message, StandardCharsets.UTF_8));
                HttpResponse<Void> r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build(),
                        HttpResponse.BodyHandlers.discarding());
                status = r.statusCode() < 300 ? "sent" : "failed";
            }
        } catch (Exception e) {
            status = "failed";
            log.warn("SMS failed: {}", e.getMessage());
        }
        Notification n = new Notification();
        n.applicationId = app.id; n.channel = "sms"; n.recipient = app.mobile;
        n.message = message.length() > 2000 ? message.substring(0, 2000) : message; n.status = status;
        repo.save(n);
    }
}
