package com.example.productagent.persistence.repository;

import com.example.productagent.persistence.entity.ChatMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {

    List<ChatMessageEntity> findTop10ByConversationIdOrderByCreatedAtDescIdDesc(String conversationId);

    List<ChatMessageEntity> findByConversationIdOrderByCreatedAtAscIdAsc(String conversationId);
}
