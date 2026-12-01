package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.MessageTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DeleteMessageForMeHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final MessageRepository messages;
  private final UserRepository users;

  public DeleteMessageForMeHandler(
      ObjectMapper mapper, MessageRepository messages, UserRepository users) {
    this.mapper = mapper;
    this.messages = messages;
    this.users = users;
  }

  @Override
  public ActionType action() {
    return ActionType.DELETE_MESSAGE_FOR_ME;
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

    MessageTarget payload = ProtocolValidator.decodePayload(mapper, request, MessageTarget.class);
    if (messages.findVisible(payload.messageId(), session.getUserId()).isEmpty()) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Message was not found");
    }
    messages.deleteForUser(session.getUserId(), List.of(payload.messageId()));
    return new ResponseEnvelope(request.requestId(), true, mapper.createObjectNode(), null, null);
  }
}
