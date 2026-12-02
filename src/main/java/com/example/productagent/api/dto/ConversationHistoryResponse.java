package com.example.productagent.api.dto;

import java.util.List;

public record ConversationHistoryResponse(
        String conversationId,
        List<HistoryMessageResponse> messages
) {
}
