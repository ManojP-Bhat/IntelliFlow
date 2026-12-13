package com.intelliflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.intelliflow.analyzer.Language;
import com.intelliflow.dto.AiInsight;
import com.intelliflow.dto.ChatTurn;
import com.intelliflow.dto.ReviewResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional AI feedback. Two providers are supported:
 * - Google Gemini (GEMINI_API_KEY) - has a free tier, no payment needed. Used first when its key is set.
 * - Anthropic Claude (ANTHROPIC_API_KEY) - paid.
 * - If no API key is configured, the feature is simply "off" and the rule-based review is used.
 * - If the AI call fails for any reason, we return a friendly message - the review never breaks.
 * Everything produced here is labelled "AI-generated".
 *
 * How to switch it on: see the "AI Setup" page in the app (or HOW_TO_RUN.md, section 6).
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final String LABEL = "AI-generated";
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    public static final String DEFAULT_GEMINI_MODEL = "gemini-3.1-flash-lite";

    /** Which AI service the key belongs to. */
    public enum Provider { NONE, GEMINI, ANTHROPIC }
    private static final int MAX_CODE_CHARS = 6000;
    /**
     * Claude 5.x models may "think" before answering and thinking tokens count toward max_tokens.
     * A small limit could be used up before any text is written, so we never go below this
     * (you are only billed for the tokens that are really produced).
     */
    private static final int MIN_OUTPUT_TOKENS = 1500;

    private final Provider provider;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Autowired
    public AiService(@Value("${intelliflow.ai.gemini-api-key:}") String geminiKey,
                     @Value("${intelliflow.ai.gemini-model:" + DEFAULT_GEMINI_MODEL + "}") String geminiModel,
                     @Value("${intelliflow.ai.api-key:}") String apiKey,
                     @Value("${intelliflow.ai.model:claude-haiku-5-5}") String model,
                     @Value("${intelliflow.ai.timeout-seconds:25}") int timeoutSeconds,
                     ObjectMapper mapper) {
        String gemini = geminiKey == null ? "" : geminiKey.trim();
        String anthropic = apiKey == null ? "" : apiKey.trim();
        if (!gemini.isEmpty()) {               // free option first
            this.provider = Provider.GEMINI;
            this.apiKey = gemini;
            this.model = geminiModel == null || geminiModel.isBlank() ? DEFAULT_GEMINI_MODEL : geminiModel.trim();
        } else {
            this.provider = anthropic.isEmpty() ? Provider.NONE : Provider.ANTHROPIC;
            this.apiKey = anthropic;
            this.model = model == null || model.isBlank() ? "claude-haiku-5-5" : model.trim();
        }
        this.timeoutSeconds = timeoutSeconds;
        this.mapper = mapper;
        if (provider != Provider.NONE) log.info("AI feedback is ON ({} - model {})", provider, this.model);
    }

    /** Claude-only constructor (kept for existing tests). */
    public AiService(String apiKey, String model, int timeoutSeconds, ObjectMapper mapper) {
        this("", null, apiKey, model, timeoutSeconds, mapper);
    }

    /** True when an API key is configured. */
    public boolean isEnabled() {
        return provider != Provider.NONE;
    }

    /** GEMINI, ANTHROPIC or NONE (shown on the AI Setup page). */
    public Provider getProvider() {
        return provider;
    }

    /** The model name in use (shown on the AI Setup page). The key itself is never exposed. */
    public String getModel() {
        return model;
    }

    // ------------------------------------------------------------------ review feedback
    /** Returned when the student unticks "Include AI feedback": no API call is made. */
    public AiInsight skipped() {
        return new AiInsight(false, LABEL,
                "AI feedback was not requested for this review. The rule-based review above is complete without it.",
                List.of());
    }

    public AiInsight review(Language language, String code, ReviewResult result) {
        if (apiKey.isEmpty()) {
            return new AiInsight(false, LABEL,
                    "AI feedback is turned off. Open \"AI Setup\" in the menu to switch it on. "
                            + "The rule-based review above works without it.", List.of());
        }
        String snippet = code.length() > MAX_CODE_CHARS ? code.substring(0, MAX_CODE_CHARS) + "\n... (truncated)" : code;
        String prompt = "Language: " + language.getLabel() + "\n"
                + "Rule-based findings: time complexity " + result.timeComplexity + ", space complexity "
                + result.spaceComplexity + ", patterns " + result.detectedPatterns + ", issues " + result.issues + ".\n\n"
                + "Student code:\n" + snippet + "\n\n"
                + "Return ONLY a JSON object like {\"summary\":\"2-3 encouraging sentences about the code\","
                + "\"suggestions\":[\"up to 3 short, concrete improvements\"]}";

        Outcome o = call("You are a friendly programming tutor reviewing a student's code. "
                        + "Reply with ONLY the requested JSON - no markdown fences, no extra text.",
                List.of(new ChatTurn("user", prompt)), 700);
        if (!o.ok()) return unavailable(o.error());

        String text = o.text().replaceAll("(?s)^```(?:json)?\\s*|\\s*```$", "").trim();
        try {
            JsonNode json = mapper.readTree(text);
            List<String> suggestions = new ArrayList<>();
            for (JsonNode s : json.path("suggestions")) suggestions.add(s.asText());
            String summary = json.path("summary").asText("");
            return new AiInsight(true, LABEL, summary.isBlank() ? o.text() : summary, suggestions);
        } catch (Exception e) {
            // The model answered in plain text instead of JSON. That is still useful feedback - show it as it is.
            log.info("AI answer was not JSON, showing it as plain text");
            return new AiInsight(true, LABEL, o.text(), List.of());
        }
    }

    // ------------------------------------------------------------------ chat (used by the Assistant)
    /** Result of a chat call: ok=false means "use the built-in knowledge base instead". */
    public record ChatResult(boolean ok, String text, String error) {
    }

    /**
     * Sends a conversation to the AI service. The first turn must have role "user" and roles must alternate
     * (AssistantService prepares this). Never throws: failures are returned as ChatResult(false, ...).
     */
    public ChatResult chat(String system, List<ChatTurn> turns, int maxTokens) {
        if (apiKey.isEmpty()) return new ChatResult(false, null, "AI is turned off");
        Outcome o = call(system, turns, maxTokens);
        return o.ok() ? new ChatResult(true, o.text(), null) : new ChatResult(false, null, o.error());
    }

    /** A tiny request used by the "Test connection" button on the AI Setup page. */
    public ChatResult ping() {
        if (apiKey.isEmpty()) return new ChatResult(false, null, "no API key is configured");
        return chat("You are a connection test. Reply with the single word OK.",
                List.of(new ChatTurn("user", "ping")), 50);
    }

    // ------------------------------------------------------------------ one place that talks to the API
    private record Outcome(boolean ok, String text, String error) {
        /** ok=true with text, or a failure when the AI returned nothing. */
        Outcome withText(String out) {
            if (out == null || out.isEmpty()) return new Outcome(false, null, "the AI returned no text");
            return new Outcome(true, out, null);
        }
    }

    private Outcome call(String system, List<ChatTurn> turns, int maxTokens) {
        return provider == Provider.GEMINI ? callGemini(system, turns, maxTokens) : callAnthropic(system, turns, maxTokens);
    }

    /** Google Gemini generateContent API. The key goes in a header, never in the URL. */
    private Outcome callGemini(String system, List<ChatTurn> turns, int maxTokens) {
        try {
            ObjectNode body = mapper.createObjectNode();
            body.putObject("systemInstruction").putArray("parts").addObject().put("text", system);
            ArrayNode contents = body.putArray("contents");
            for (ChatTurn t : turns) {
                ObjectNode c = contents.addObject();
                c.put("role", "assistant".equals(t.role()) ? "model" : "user");   // Gemini calls the AI side "model"
                c.putArray("parts").addObject().put("text", t.content());
            }
            body.putObject("generationConfig").put("maxOutputTokens", Math.max(maxTokens, MIN_OUTPUT_TOKENS));
            HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(GEMINI_URL, model)))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("content-type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                String why = explain(response.statusCode(), response.body());
                log.warn("AI call failed: HTTP {} - {}", response.statusCode(), why);
                return new Outcome(false, null, why);
            }
            return new Outcome(true, null, null).withText(geminiText(mapper.readTree(response.body())));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(false, null, "the request was interrupted");
        } catch (Exception e) {
            log.warn("AI call failed: {}", e.toString());
            return new Outcome(false, null, "could not reach the AI service (check your internet connection)");
        }
    }

    /** Joins the answer parts of the first candidate, skipping "thought" parts. Empty string if none. */
    static String geminiText(JsonNode root) {
        StringBuilder text = new StringBuilder();
        for (JsonNode part : root.path("candidates").path(0).path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false)) text.append(part.path("text").asText(""));
        }
        return text.toString().trim();
    }

    private Outcome callAnthropic(String system, List<ChatTurn> turns, int maxTokens) {
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("max_tokens", Math.max(maxTokens, MIN_OUTPUT_TOKENS));
            // Short, simple tasks: ask the Claude 5.x models for low effort (faster and cheaper).
            if (supportsEffort(model)) body.putObject("output_config").put("effort", "low");
            body.put("system", system);
            ArrayNode messages = body.putArray("messages");
            for (ChatTurn t : turns) {
                ObjectNode m = messages.addObject();
                m.put("role", t.role());
                m.put("content", t.content());
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(API_URL))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("content-type", "application/json")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                String why = explain(response.statusCode(), response.body());
                log.warn("AI call failed: HTTP {} - {}", response.statusCode(), why);
                return new Outcome(false, null, why);
            }
            JsonNode root = mapper.readTree(response.body());
            // The answer can start with a "thinking" block, so collect the blocks of type "text" (not content[0]).
            StringBuilder text = new StringBuilder();
            for (JsonNode block : root.path("content")) {
                if ("text".equals(block.path("type").asText())) text.append(block.path("text").asText(""));
            }
            String out = text.toString().trim();
            if (out.isEmpty()) {
                String why = "the AI returned no text (stop reason: " + root.path("stop_reason").asText("unknown") + ")";
                log.warn("AI call: {}", why);
                return new Outcome(false, null, why);
            }
            return new Outcome(true, out, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(false, null, "the request was interrupted");
        } catch (Exception e) {
            log.warn("AI call failed: {}", e.toString());
            return new Outcome(false, null, "could not reach the AI service (check your internet connection)");
        }
    }

    /** Claude 5.x models (haiku / sonnet / opus) accept the "effort" setting; older models do not. */
    private static boolean supportsEffort(String modelName) {
        return modelName.matches("^claude-(haiku|sonnet|opus)-5.*");
    }

    /** Turns an HTTP error into a sentence a student can act on. */
    private String explain(int status, String body) {
        String apiMessage = "";
        try {
            apiMessage = mapper.readTree(body).path("error").path("message").asText("");
        } catch (Exception ignored) {
            // body was not JSON
        }
        if (apiMessage.length() > 200) apiMessage = apiMessage.substring(0, 200);
        if (provider == Provider.GEMINI) return explainGemini(status, apiMessage);
        switch (status) {
            case 401:
                return "the API key was rejected (check that the whole key was copied, with no spaces or quotes)";
            case 403:
                return "this API key is not allowed to use this model";
            case 404:
                return "the model name was not found (check INTELLIFLOW_AI_MODEL)";
            case 429:
                return "too many requests or the usage limit was reached - try again in a minute";
            case 400:
                if (apiMessage.toLowerCase().contains("credit")) {
                    return "the Anthropic account has no credit left (add credit in the Console under Billing)";
                }
                return apiMessage.isEmpty() ? "the AI service rejected the request (HTTP 400)"
                        : "the AI service rejected the request: " + apiMessage;
            default:
                return status >= 500 ? "the AI service is temporarily unavailable (HTTP " + status + ")"
                        : "the AI service returned HTTP " + status;
        }
    }

    /** Gemini errors: Google's own message is usually clear, so it is passed on. */
    private String explainGemini(int status, String apiMessage) {
        String m = apiMessage.toLowerCase();
        if (m.contains("api key not valid") || m.contains("api_key_invalid")) {
            return "the Gemini API key was rejected (copy the whole key again from Google AI Studio, no spaces or quotes)";
        }
        if (status == 404) return "the Gemini model was not found (set GEMINI_MODEL, e.g. " + DEFAULT_GEMINI_MODEL + ")";
        if (status == 429) return "the Gemini free-tier limit was reached - wait a minute and try again";
        if (m.contains("free tier")) {
            return "Google says the free tier is not available for this project (" + apiMessage + "). "
                    + "Try a different free model in GEMINI_MODEL, or create the key in a new AI Studio project";
        }
        if (status >= 500) return "the Gemini service is temporarily unavailable (HTTP " + status + ")";
        return apiMessage.isEmpty() ? "the Gemini service returned HTTP " + status
                : "the Gemini service rejected the request: " + apiMessage;
    }

    private AiInsight unavailable(String reason) {
        return new AiInsight(false, LABEL, "AI feedback is unavailable right now: " + reason
                + ". The rule-based review above is still valid.", List.of());
    }
}
