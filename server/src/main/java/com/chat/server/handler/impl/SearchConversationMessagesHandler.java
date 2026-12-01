package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class SearchConversationMessagesHandler implements ActionHandler {
  private final MessageSearchHandlerSupport support;

  public SearchConversationMessagesHandler(
      ObjectMapper mapper,
      ConversationMemberRepository members,
      ConversationRepository conversations,
      MessageRepository messages,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    support =
        new MessageSearchHandlerSupport(mapper, members, conversations, messages, users, sessions);
  }

  @Override
  public ActionType action() {
    return ActionType.SEARCH_CONVERSATION_MESSAGES;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    return support.handle(request, session, false);
  }
}
