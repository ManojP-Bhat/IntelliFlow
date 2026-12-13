package com.intelliflow.controller;

import com.intelliflow.config.CurrentUser;
import com.intelliflow.dto.AssistantRequest;
import com.intelliflow.dto.AssistantResponse;
import com.intelliflow.service.AssistantService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * POST /api/assistant/ask     ask a doubt (anyone; limited to a few questions per minute)
 * GET  /api/assistant/status  is the optional AI mode switched on?
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/ask")
    public AssistantResponse ask(@RequestBody AssistantRequest request, HttpServletRequest http) {
        Long userId = CurrentUser.idOrNull();
        String key = userId != null ? "u:" + userId : "ip:" + http.getRemoteAddr();
        return assistantService.ask(request, key);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        boolean ai = assistantService.aiEnabled();
        return Map.of("aiEnabled", ai, "mode", ai ? "AI + knowledge base" : "Knowledge base");
    }
}
