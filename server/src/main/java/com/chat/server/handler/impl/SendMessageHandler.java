package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.chat.SendMessageRequest;
import com.chat.common.dto.event.MessageEvent;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.MessageType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.MessageView;
import com.chat.server.model.EncryptedPayload;
import com.chat.server.model.ConversationKeyVersion;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserActivityLogRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SendMessageHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final ConversationRepository conversations;
  private final ConversationKeyRepository conversationKeys;
  private final ConversationMemberRepository members;
  private final MessageRepository messages;
  private final UserActivityLogRepository activityLogs;
  private final UserBlockRepository blocks;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public SendMessageHandler(
      ObjectMapper mapper,
      ConversationRepository conversations,
      ConversationKeyRepository conversationKeys,
      ConversationMemberRepository members,
      MessageRepository messages,
      UserActivityLogRepository activityLogs,
      UserBlockRepository blocks,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.conversations = conversations;
    this.conversationKeys = conversationKeys;
    this.members = members;
    this.messages = messages;
    this.activityLogs = activityLogs;
    this.blocks = blocks;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.SEND_MESSAGE;
  }

  @Override
  @Transactional
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }
    ResponseEnvelope accountError =
        SocialSummarySupport.activeAccountError(request, users.findById(session.getUserId()));
    if (accountError != null) {
      return accountError;
    }

    SendMessageRequest payload =
        ProtocolValidator.decodePayload(mapper, request, SendMessageRequest.class);
    long senderId = session.getUserId();
    long conversationId = payload.conversationId();
    var conversation = conversations.findById(conversationId).orElse(null);
    if (conversation == null) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Conversation was not found");
    }
    if (conversation.type() == ConversationType.GROUP) {
      conversation = conversations.lockGroup(conversationId).orElse(null);
      if (conversation == null) {
        return SocialSummarySupport.error(
            request, ErrorCode.INVALID_MEMBERSHIP, "Group conversation was not found");
      }
    }
    if (members.findActive(conversationId, senderId).isEmpty()) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Active conversation membership is required");
    }

    if (conversation.type() == ConversationType.GROUP) {
      if (conversation.encryptionEnabled()) {
        if (payload.encryptedContent() == null) {
          return SocialSummarySupport.error(
              request, ErrorCode.ENCRYPTION_REQUIRED, "Encrypted groups require ciphertext");
        }
        ConversationKeyVersion active =
            conversationKeys.findActiveVersion(conversationId).orElse(null);
        if (active == null || active.keyVersion() != payload.encryptedContent().keyVersion()) {
          return SocialSummarySupport.error(
              request, ErrorCode.KEY_ROTATION_REQUIRED, "The group key must be rotated before sending");
        }
      } else if (payload.encryptedContent() != null) {
        return SocialSummarySupport.error(
            request, ErrorCode.ENCRYPTION_REQUIRED, "This group accepts plaintext messages only");
      }

      long messageId;
      if (payload.encryptedContent() == null) {
        messageId = messages.insertPlain(conversationId, senderId, payload.body());
      } else {
        var encrypted = payload.encryptedContent();
        messageId =
            messages.insertEncrypted(
                conversationId,
                senderId,
                new EncryptedPayload(
                    encrypted.keyVersion(),
                    encrypted.ciphertext(),
                    encrypted.nonce(),
                    encrypted.authenticationTag()));
      }
      conversations.touch(conversationId);
      activityLogs.recordGroupChat(senderId, conversationId);
      MessageView saved =
          messages
              .findVisible(messageId, senderId)
              .orElseThrow(() -> new IllegalStateException("Inserted message is not visible"));
      MessageInfo message = ChatHandlerSupport.toMessageInfo(saved, sessions);
      EventEnvelope event =
          new EventEnvelope(
              UUID.randomUUID().toString(),
              MessageType.GROUP_MESSAGE_RECEIVED,
              mapper.valueToTree(new MessageEvent(message)));
      List<Long> recipientIds = members.findActiveMemberIds(conversationId);
      SocialSummarySupport.afterCommit(() -> sessions.sendToUsers(recipientIds, event));
      return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(message), null, null);
    }

    if (payload.encryptedContent() != null) {
      return SocialSummarySupport.error(
          request, ErrorCode.ENCRYPTION_REQUIRED, "Direct conversations accept plaintext messages only");
    }

    List<Long> participantIds = members.findActiveMemberIds(conversationId);
    long recipientId =
        participantIds.stream()
            .filter(participantId -> participantId != senderId)
            .findFirst()
            .orElse(0L);
    if (recipientId == 0L || participantIds.size() != 2) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Direct conversation membership is invalid");
    }
    var recipient = users.findById(recipientId).orElse(null);
    if (recipient == null || recipient.accountStatus() == AccountStatus.DELETED) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.ACCOUNT_DELETED,
          "Cannot send messages to a deactivated account");
    }
    if (blocks.isBlockedEitherWay(senderId, recipientId)) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.BLOCKED_RELATIONSHIP,
          "Messages cannot be sent due to a blocked relationship");
    }

    long messageId = messages.insertPlain(conversationId, senderId, payload.body());
    conversations.touch(conversationId);
    activityLogs.recordDirectChat(senderId, conversationId, recipientId);
    MessageView saved =
        messages
            .findVisible(messageId, senderId)
            .orElseThrow(() -> new IllegalStateException("Inserted message is not visible"));
    MessageInfo message = ChatHandlerSupport.toMessageInfo(saved, sessions);

    EventEnvelope event =
        new EventEnvelope(
            UUID.randomUUID().toString(),
            MessageType.DIRECT_MESSAGE_RECEIVED,
            mapper.valueToTree(new MessageEvent(message)));
    SocialSummarySupport.afterCommit(() -> sessions.sendToUser(recipientId, event));
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(message), null, null);
  }
}
