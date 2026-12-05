package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public final class UnblockUserHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserBlockRepository userBlocks;

  public UnblockUserHandler(ObjectMapper mapper, UserBlockRepository userBlocks) {
    this.mapper = mapper;
    this.userBlocks = userBlocks;
  }

  @Override
  public ActionType action() {
    return ActionType.UNBLOCK_USER;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }
    UserTarget payload = ProtocolValidator.decodePayload(mapper, request, UserTarget.class);
    if (!userBlocks.unblock(session.getUserId(), payload.targetUserId())) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "User is not blocked");
    }
    return new ResponseEnvelope(request.requestId(), true, mapper.createObjectNode(), null, null);
  }
}
