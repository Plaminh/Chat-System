package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.User;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class AdminDeleteUserHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository userRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminDeleteUserHandler(
      ObjectMapper mapper, UserRepository userRepository, OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.userRepository = userRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_DELETE_USER;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    UserTarget target = ProtocolValidator.decodePayload(mapper, request, UserTarget.class);

    if (target == null || target.targetUserId() <= 0) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INVALID_REQUEST, "Valid targetUserId is required");
    }

    long userId = target.targetUserId();
    Optional<User> userOpt = userRepository.findById(userId);
    if (userOpt.isEmpty()) {
      return new ResponseEnvelope(requestId, false, null, ErrorCode.NOT_FOUND, "User not found");
    }

    User user = userOpt.get();
    if (user.accountStatus() == AccountStatus.DELETED || user.deletedAt() != null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.CONFLICT, "User is already deleted");
    }

    boolean deleted = userRepository.softDelete(userId);
    if (!deleted) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INTERNAL_ERROR, "Failed to soft delete user");
    }

    if (sessionRegistry != null) {
      sessionRegistry.disconnectUser(userId);
    }

    return new ResponseEnvelope(requestId, true, mapper.createObjectNode(), null, null);
  }
}
