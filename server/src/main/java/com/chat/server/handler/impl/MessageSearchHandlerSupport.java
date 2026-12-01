package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.MessageSearchHit;
import com.chat.common.dto.chat.MessageSearchRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.model.MessageView;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

final class MessageSearchHandlerSupport {
  private final ObjectMapper mapper;
  private final ConversationMemberRepository members;
  private final ConversationRepository conversations;
  private final MessageRepository messages;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  MessageSearchHandlerSupport(
      ObjectMapper mapper,
      ConversationMemberRepository members,
      ConversationRepository conversations,
      MessageRepository messages,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.members = members;
    this.conversations = conversations;
    this.messages = messages;
    this.users = users;
    this.sessions = sessions;
  }

  ResponseEnvelope handle(RequestEnvelope request, SessionContext session, boolean allConversations)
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

    MessageSearchRequest payload =
        ProtocolValidator.decodePayload(mapper, request, MessageSearchRequest.class);
    Long conversationId = allConversations ? null : payload.conversationId();
    if (!allConversations && conversationId == null) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Conversation membership is required");
    }
    if (conversationId != null
        && members.findActive(conversationId, session.getUserId()).isEmpty()) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Active conversation membership is required");
    }

    PageResult<MessageView> found =
        messages.search(
            session.getUserId(),
            conversationId,
            payload.query(),
            payload.dateRange(),
            payload.page());
    List<MessageSearchHit> items =
        found.items().stream()
            .map(
                item -> {
                  var message = item.message();
                  var conversation = conversations.findById(message.conversationId()).orElseThrow();
                  String conversationName =
                      conversation.type() == ConversationType.DIRECT
                          ? conversations
                              .findDirectPeer(message.conversationId(), session.getUserId())
                              .map(peer -> peer.fullName())
                              .orElse("Direct conversation")
                          : conversation.name();
                  return new MessageSearchHit(
                      message.messageId(),
                      message.conversationId(),
                      conversationName,
                      item.sender() == null
                          ? null
                          : SocialSummarySupport.toSummary(item.sender(), sessions),
                      message.createdAt(),
                      message.body());
                })
            .toList();
    PageResult<MessageSearchHit> result =
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
