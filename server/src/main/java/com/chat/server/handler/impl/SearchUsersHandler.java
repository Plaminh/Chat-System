package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SearchUsersHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public SearchUsersHandler(
      ObjectMapper mapper, UserRepository users, OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.SEARCH_USERS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    UserSearchRequest payload =
        ProtocolValidator.decodePayload(mapper, request, UserSearchRequest.class);
    PageResult<UserBrief> page =
        users.search(
            session.getUserId(),
            payload.query() == null ? null : payload.query().trim(),
            payload.page());

    List<UserSummary> items =
        page.items().stream()
            .map(brief -> SocialSummarySupport.toSummary(brief, sessions))
            .toList();
    PageResult<UserSummary> result =
        new PageResult<>(items, page.page(), page.size(), page.totalItems(), page.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
