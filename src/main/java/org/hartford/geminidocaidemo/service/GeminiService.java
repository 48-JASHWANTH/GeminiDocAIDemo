package org.hartford.geminidocaidemo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hartford.geminidocaidemo.model.DocumentResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.Map;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private static final Map<String, String> PROMPTS = Map.of(
        "insurance", """
            Extract the following fields from this insurance document:
            - name (full name of the insured)
            - policy_number
            - date (in yyyy-MM-dd format)
            - confidence (0.0 to 1.0 score of your extraction confidence)
            Return ONLY a valid JSON object with keys: name, policy_number, date, confidence.
            """,
        "general", """
            Extract the following fields from this document:
            - name
            - policy_number
            - date (in yyyy-MM-dd format)
            - confidence (0.0 to 1.0 score of your extraction confidence)
            Return ONLY a valid JSON object with keys: name, policy_number, date, confidence.
            """
    );

    public DocumentResult extractFromBytes(byte[] fileBytes, String mimeType, String docType) throws Exception {
        String prompt = PROMPTS.getOrDefault(docType, PROMPTS.get("general"));
        String base64Data = Base64.getEncoder().encodeToString(fileBytes);

        Map<String, Object> body = Map.of(
            "contents", new Object[]{
                Map.of("parts", new Object[]{
                    Map.of("text", prompt),
                    Map.of("inline_data", Map.of("mime_type", mimeType, "data", base64Data))
                })
            }
        );

        String requestBody = mapper.writeValueAsString(body);
        log.debug("Sending request to Gemini API for docType={}", docType);

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + "?key=" + apiKey))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        log.debug("Gemini response status: {}", response.statusCode());

        if (response.statusCode() != 200)
            throw new RuntimeException("Gemini API error " + response.statusCode() + ": " + response.body());

        return parseGeminiResponse(response.body());
    }

    private DocumentResult parseGeminiResponse(String responseBody) throws Exception {
        JsonNode root = mapper.readTree(responseBody);
        String text = root.path("candidates").get(0)
            .path("content").path("parts").get(0)
            .path("text").asText();

        // Strip markdown code fences if present
        text = text.replaceAll("(?s)```json\\s*|```", "").trim();
        log.debug("Extracted text from Gemini: {}", text);

        JsonNode extracted = mapper.readTree(text);
        return DocumentResult.builder()
            .name(extracted.path("name").asText(null))
            .policyNumber(extracted.path("policy_number").asText(null))
            .date(extracted.path("date").asText(null))
            .confidence(extracted.has("confidence") ? extracted.path("confidence").asDouble() : null)
            .build();
    }
}
