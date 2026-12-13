package com.intelliflow.controller;

import com.intelliflow.assistant.RateLimiter;
import com.intelliflow.config.CurrentUser;
import com.intelliflow.exception.TooManyRequestsException;
import com.intelliflow.service.AiService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * GET  /api/ai/status  is AI feedback switched on, and which model?   (public; never returns the key)
 * POST /api/ai/test    sends one tiny request to check the key works   (login required, 5 per 10 minutes)
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService ai;
    private final RateLimiter testLimiter = new RateLimiter(5, 10 * 60 * 1000L);

    public AiController(AiService ai) {
        this.ai = ai;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("enabled", ai.isEnabled(), "model", ai.getModel(), "provider", ai.getProvider().name());
    }

    @PostMapping("/test")
    public Map<String, Object> test() {
        Long userId = CurrentUser.require();
        if (!testLimiter.allow("u:" + userId)) {
            throw new TooManyRequestsException("Too many connection tests. Please wait a few minutes.");
        }
        AiService.ChatResult r = ai.ping();
        if (r.ok()) {
            return Map.of("ok", true, "message", "Connection works. Model \"" + ai.getModel() + "\" answered: " + r.text());
        }
        return Map.of("ok", false, "message", "The test failed: " + r.error() + ".");
    }
}
