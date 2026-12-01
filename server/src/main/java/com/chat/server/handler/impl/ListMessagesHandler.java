package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.MessageHistoryRequest;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.common.PageResult;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.MessageView;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ListMessagesHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final ConversationMemberRepository members;
  private final MessageRepository messages;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public ListMessagesHandler(
      ObjectMapper mapper,
      ConversationMemberRepository members,
      MessageRepository messages,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.members = members;
    this.messages = messages;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_MESSAGES;
  }

  @Override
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

    MessageHistoryRequest payload =
        ProtocolValidator.decodePayload(mapper, request, MessageHistoryRequest.class);
    if (members.findActive(payload.conversationId(), session.getUserId()).isEmpty()) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Conversation membership is required");
    }
    PageResult<MessageView> found =
        messages.findHistory(payload.conversationId(), session.getUserId(), payload.page());
    List<MessageInfo> items =
        found.items().stream()
            .map(item -> ChatHandlerSupport.toMessageInfo(item, sessions))
            .toList();
    PageResult<MessageInfo> result =
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
