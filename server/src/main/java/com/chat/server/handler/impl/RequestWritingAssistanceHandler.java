package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.writing.WritingAssistRequest;
import com.chat.common.dto.writing.WritingAssistResponse;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.UserRepository;
import com.chat.server.service.WritingAssistanceClient;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class RequestWritingAssistanceHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final WritingAssistanceClient writingAssistance;

  public RequestWritingAssistanceHandler(
      ObjectMapper mapper, UserRepository users, WritingAssistanceClient writingAssistance) {
    this.mapper = mapper;
    this.users = users;
    this.writingAssistance = writingAssistance;
  }

  @Override
  public ActionType action() {
    return ActionType.REQUEST_WRITING_ASSISTANCE;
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

    WritingAssistRequest payload =
        ProtocolValidator.decodePayload(mapper, request, WritingAssistRequest.class);
    if (!writingAssistance.isConfigured()) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.UNSUPPORTED_OPERATION,
          "Writing assistance requires a server-side provider API key");
    }
    WritingAssistResponse result = new WritingAssistResponse(writingAssistance.generate(payload));
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
