package com.intelliflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Choosing the AI provider and reading Gemini answers (no network, no real key).
 * Run with:  mvn test
 */
class GeminiProviderTests {

    private final ObjectMapper mapper = new ObjectMapper();

    private AiService service(String geminiKey, String anthropicKey) {
        return new AiService(geminiKey, "", anthropicKey, "claude-haiku-5-5", 5, mapper);
    }

    @Test
    void noKeysMeansAiIsOff() {
        AiService ai = service("", "");
        assertFalse(ai.isEnabled());
        assertEquals(AiService.Provider.NONE, ai.getProvider());
    }

    @Test
    void geminiKeySelectsGeminiWithFreeDefaultModel() {
        AiService ai = service("g-key", "");
        assertTrue(ai.isEnabled());
        assertEquals(AiService.Provider.GEMINI, ai.getProvider());
        assertEquals(AiService.DEFAULT_GEMINI_MODEL, ai.getModel());
    }

    @Test
    void anthropicKeyAloneStillWorks() {
        AiService ai = service("", "sk-ant-x");
        assertEquals(AiService.Provider.ANTHROPIC, ai.getProvider());
        assertEquals("claude-haiku-5-5", ai.getModel());
    }

    @Test
    void geminiWinsWhenBothKeysAreSet() {
        assertEquals(AiService.Provider.GEMINI, service("g-key", "sk-ant-x").getProvider());
    }

    @Test
    void customGeminiModelIsUsed() {
        AiService ai = new AiService("g-key", "gemini-3-flash-preview", "", "", 5, mapper);
        assertEquals("gemini-3-flash-preview", ai.getModel());
    }

    @Test
    void geminiAnswerTextSkipsThoughtParts() throws Exception {
        String json = "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":["
                + "{\"text\":\"thinking...\",\"thought\":true},"
                + "{\"text\":\"{\\\"summary\\\":\\\"Good\\\"}\"}]}}]}";
        assertEquals("{\"summary\":\"Good\"}", AiService.geminiText(mapper.readTree(json)));
    }

    @Test
    void emptyGeminiAnswerGivesEmptyText() throws Exception {
        assertEquals("", AiService.geminiText(mapper.readTree("{\"candidates\":[]}")));
    }
}
