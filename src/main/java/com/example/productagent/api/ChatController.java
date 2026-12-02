package com.example.productagent.api;

import com.example.productagent.api.dto.ChatRequest;
import com.example.productagent.api.dto.ChatResponse;
import com.example.productagent.api.dto.ConversationHistoryResponse;
import com.example.productagent.config.RequestIdFilter;
import com.example.productagent.service.AgentService;
import com.example.productagent.service.ConversationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final AgentService agentService;
    private final ConversationService conversationService;

    public ChatController(
            AgentService agentService,
            ConversationService conversationService) {
        this.agentService = agentService;
        this.conversationService = conversationService;
    }

    @PostMapping("/chat")
    public ChatResponse chat(
            @Valid @RequestBody ChatRequest request,
            HttpServletRequest servletRequest) {
        String requestId = String.valueOf(
                servletRequest.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE));
        return agentService.chat(request, requestId);
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ConversationHistoryResponse history(
            @PathVariable String conversationId) {
        return conversationService.history(conversationId);
    }
}
