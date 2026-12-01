package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.ConversationOverview;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ListConversationsHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final ConversationRepository conversations;
  private final MessageRepository messages;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public ListConversationsHandler(
      ObjectMapper mapper,
      ConversationRepository conversations,
      MessageRepository messages,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.conversations = conversations;
    this.messages = messages;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_CONVERSATIONS;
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

    PageRequest page = ProtocolValidator.decodePayload(mapper, request, PageRequest.class);
    PageResult<ConversationOverview> found = conversations.findForUser(session.getUserId(), page);
    List<ConversationSummary> items =
        found.items().stream()
            .map(
                overview -> {
                  var conversation = overview.conversation();
                  var latest =
                      messages
                          .findLatestVisible(conversation.conversationId(), session.getUserId())
                          .orElse(null);
                  return ChatHandlerSupport.toConversationSummary(
                      conversation, overview.directPeer(), latest, sessions);
                })
            .toList();
    PageResult<ConversationSummary> result =
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
