package com.chat.server.handler.impl;

import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.encryption.EncryptedMessageContent;
import com.chat.common.dto.user.UserSummary;
import com.chat.server.model.Conversation;
import com.chat.server.model.Message;
import com.chat.server.model.MessageView;
import com.chat.server.model.UserBrief;
import com.chat.server.session.OnlineSessionRegistry;

final class ChatHandlerSupport {
  private ChatHandlerSupport() {}

  static MessageInfo toMessageInfo(MessageView view, OnlineSessionRegistry sessions) {
    Message message = view.message();
    UserSummary sender =
        view.sender() == null ? null : SocialSummarySupport.toSummary(view.sender(), sessions);
    if (message.unsentAt() != null) {
      return new MessageInfo(
          message.messageId(),
          message.conversationId(),
          sender,
          null,
          null,
          message.createdAt(),
          message.unsentAt(),
          message.unsentBy());
    }

    EncryptedMessageContent encryptedContent =
        message.contentEncrypted()
            ? new EncryptedMessageContent(
                message.encryptionKeyVersion(),
                message.ciphertext(),
                message.encryptionNonce(),
                message.authenticationTag())
            : null;
    return new MessageInfo(
        message.messageId(),
        message.conversationId(),
        sender,
        message.body(),
        encryptedContent,
        message.createdAt(),
        null,
        null);
  }

  static ConversationSummary toConversationSummary(
      Conversation conversation,
      UserBrief directPeer,
      MessageView latestMessage,
      OnlineSessionRegistry sessions) {
    UserSummary peer =
        directPeer == null ? null : SocialSummarySupport.toSummary(directPeer, sessions);
    return new ConversationSummary(
        conversation.conversationId(),
        conversation.type(),
        conversation.name(),
        peer,
        conversation.encryptionEnabled(),
        latestMessage == null ? null : toMessageInfo(latestMessage, sessions),
        conversation.updatedAt());
  }
}
