package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public final class ListBlockedUsersHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserBlockRepository userBlocks;
  private final OnlineSessionRegistry sessions;

  public ListBlockedUsersHandler(
      ObjectMapper mapper, UserBlockRepository userBlocks, OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.userBlocks = userBlocks;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_BLOCKED_USERS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }
    List<UserSummary> blocked =
        userBlocks.findBlockedBy(session.getUserId()).stream()
            .map(brief -> SocialSummarySupport.toSummary(brief, sessions))
            .toList();
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(blocked), null, null);
  }
}
