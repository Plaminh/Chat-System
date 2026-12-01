package com.chat.common.dto.chat;

import static com.chat.common.protocol.ContractChecks.positive;
import static com.chat.common.protocol.ContractChecks.required;

import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ConversationType;
import java.time.OffsetDateTime;

public record ConversationSummary(
    long conversationId,
    ConversationType type,
    String name,
    UserSummary directPeer,
    boolean encryptionEnabled,
    MessageInfo latestMessage,
    OffsetDateTime updatedAt) {
  public ConversationSummary {
    conversationId = positive(conversationId, "conversationId");
    type = required(type, "type");
    updatedAt = required(updatedAt, "updatedAt");
    if (type == ConversationType.DIRECT
        && (name != null || encryptionEnabled || directPeer == null)) {
      throw new IllegalArgumentException(
          "direct conversations need a peer and cannot have a name or encryption");
    }
    if (type == ConversationType.GROUP && (name == null || name.isBlank() || directPeer != null)) {
      throw new IllegalArgumentException("group conversations need a name and cannot have a peer");
    }
  }
}
