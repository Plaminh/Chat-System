package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class RemoveFriendHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final FriendshipRepository friendships;

  public RemoveFriendHandler(ObjectMapper mapper, FriendshipRepository friendships) {
    this.mapper = mapper;
    this.friendships = friendships;
  }

  @Override
  public ActionType action() {
    return ActionType.REMOVE_FRIEND;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    UserTarget payload = ProtocolValidator.decodePayload(mapper, request, UserTarget.class);
    long userId = session.getUserId();
    long targetUserId = payload.targetUserId();
    if (userId == targetUserId) {
      return SocialSummarySupport.error(
          request, ErrorCode.VALIDATION_FAILED, "Cannot remove yourself as a friend");
    }

    if (!friendships.delete(userId, targetUserId)) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Friendship was not found");
    }

    return new ResponseEnvelope(request.requestId(), true, mapper.createObjectNode(), null, null);
  }
}
