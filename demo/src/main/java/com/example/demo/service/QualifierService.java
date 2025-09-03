package com.example.demo.service;

import com.example.demo.dto.GenerateWebhookRequest;
import com.example.demo.dto.SubmissionRequest;
import com.example.demo.dto.WebhookResponse;
import com.example.demo.util.SqlQueries;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class QualifierService {

    private final RestTemplate restTemplate;

    public QualifierService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Value("${app.name}")
    private String name;

    @Value("${app.regNo}")
    private String regNo;

    @Value("${app.email}")
    private String email;

    @Value("${app.generateWebhookUrl}")
    private String generateWebhookUrl;

    @Value("${app.submitToReturnedWebhook:true}")
    private boolean submitToReturnedWebhook;

    @Value("${app.fallbackSubmitUrl}")
    private String fallbackSubmitUrl;

    public void runFlow() {
        System.out.println(">>> runFlow started");
        WebhookResponse wr = generateWebhook();

        if (wr == null || wr.getAccessToken() == null) {
            System.err.println("❌ Failed to obtain webhook/token. Stopping.");
            return;
        }

        String submitUrl = (submitToReturnedWebhook && wr.getWebhook() != null && !wr.getWebhook().isBlank())
                ? wr.getWebhook()
                : fallbackSubmitUrl;

        String finalSql = SqlQueries.FINAL_SQL;

        boolean ok = submitFinalQuery(submitUrl, wr.getAccessToken(), finalSql);
        System.out.println(ok ? "✅ Final SQL submitted successfully." : "❌ Submission failed.");
    }

    private WebhookResponse generateWebhook() {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            GenerateWebhookRequest body = new GenerateWebhookRequest(name, regNo, email);
            HttpEntity<GenerateWebhookRequest> req = new HttpEntity<>(body, headers);

            ResponseEntity<WebhookResponse> res = restTemplate.exchange(
                    generateWebhookUrl,
                    HttpMethod.POST,
                    req,
                    WebhookResponse.class
            );

            if (res.getStatusCode().is2xxSuccessful()) {
                WebhookResponse wr = res.getBody();
                System.out.println("🔗 Webhook URL received.");
                System.out.println("🔐 Access token received.");
                return wr;
            } else {
                System.err.println("generateWebhook non-2xx: " + res.getStatusCode());
            }
        } catch (Exception ex) {
            System.err.println("Error calling generateWebhook:");
            ex.printStackTrace();
        }
        return null;
    }

    private boolean submitFinalQuery(String submitUrl, String accessToken, String finalSql) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            // The brief shows Authorization: <accessToken> (no Bearer prefix)
            headers.set("Authorization", accessToken);

            SubmissionRequest body = new SubmissionRequest(finalSql);
            HttpEntity<SubmissionRequest> req = new HttpEntity<>(body, headers);

            ResponseEntity<String> res = restTemplate.postForEntity(submitUrl, req, String.class);
            System.out.println("Submit status: " + res.getStatusCode());
            System.out.println("Submit body  : " + res.getBody());
            return res.getStatusCode().is2xxSuccessful();
        } catch (Exception ex) {
            System.err.println("Error submitting final SQL:");
            ex.printStackTrace();
            return false;
        }
    }
}
