package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class ClearConversationHistoryHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final ConversationMemberRepository members;
  private final UserRepository users;

  public ClearConversationHistoryHandler(
      ObjectMapper mapper, ConversationMemberRepository members, UserRepository users) {
    this.mapper = mapper;
    this.members = members;
    this.users = users;
  }

  @Override
  public ActionType action() {
    return ActionType.CLEAR_CONVERSATION_HISTORY;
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

    ConversationTarget payload =
        ProtocolValidator.decodePayload(mapper, request, ConversationTarget.class);
    if (!members.clearHistory(payload.conversationId(), session.getUserId())) {
      return SocialSummarySupport.error(
          request, ErrorCode.INVALID_MEMBERSHIP, "Active conversation membership is required");
    }
    return new ResponseEnvelope(request.requestId(), true, mapper.createObjectNode(), null, null);
  }
}
