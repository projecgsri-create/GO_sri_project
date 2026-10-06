package com.project.project1.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Value("${sendgrid.api.key:${MAIL_PASSWORD:SG.roMEoSesR4CGobXMhLZW2g.MSMGz71JYEG6Aghdh-l9cAMG6Jl2bOuo74MgmR5R4XE}}")
    private String apiKey;

    @Value("${sendgrid.from.email:${spring.mail.properties.mail.smtp.from:pkumarsaini178@gmail.com}}")
    private String fromEmail;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * Send email via SendGrid HTTP REST API (HTTPS port 443)
     * This avoids Render Cloud SMTP port (587) blocking and connection timeouts.
     */
    public void sendEmail(String toEmail, String subject, String body) {
        try {
            String escapedSubject = escapeJson(subject);
            String escapedBody = escapeJson(body);

            String jsonPayload = "{"
                    + "\"personalizations\":[{\"to\":[{\"email\":\"" + toEmail + "\"}]}],"
                    + "\"from\":{\"email\":\"" + fromEmail + "\",\"name\":\"GoSri\"},"
                    + "\"subject\":\"" + escapedSubject + "\","
                    + "\"content\":[{\"type\":\"text/plain\",\"value\":\"" + escapedBody + "\"}]"
                    + "}";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.sendgrid.com/v3/mail/send"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                log.info("Email successfully sent via SendGrid HTTPS API to {} (status: {})", toEmail, status);
            } else {
                log.error("SendGrid HTTPS API returned error. Status: {}, Body: {}", status, response.body());
                throw new RuntimeException("SendGrid API Error: " + response.body());
            }
        } catch (Exception e) {
            log.error("Failed to send email via SendGrid HTTPS: {}", e.getMessage(), e);
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    private String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\b", "\\b")
                   .replace("\f", "\\f")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r")
                   .replace("\t", "\\t");
    }
}
