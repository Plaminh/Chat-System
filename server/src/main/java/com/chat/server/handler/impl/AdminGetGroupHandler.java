package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.MemberView;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class AdminGetGroupHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final ConversationRepository conversations;
  private final ConversationMemberRepository members;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public AdminGetGroupHandler(
      ObjectMapper mapper,
      ConversationRepository conversations,
      ConversationMemberRepository members,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.conversations = conversations;
    this.members = members;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_GET_GROUP;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = AdminListGroupsHandler.requireActiveAdmin(request, session, users);
    if (authError != null) {
      return authError;
    }

    GroupTarget target = ProtocolValidator.decodePayload(mapper, request, GroupTarget.class);
    Optional<Conversation> found = conversations.findById(target.groupId());
    if (found.isEmpty() || found.get().type() != ConversationType.GROUP) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Group not found");
    }

    Conversation group = found.get();
    List<MemberView> activeMembers = members.findActiveMembers(group.conversationId());
    GroupInspection inspection =
        AdminListGroupsHandler.toInspection(group, activeMembers, sessions);
    return new ResponseEnvelope(
        request.requestId(), true, mapper.valueToTree(inspection), null, null);
  }
}
