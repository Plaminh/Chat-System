package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.event.AccountStatusEvent;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.User;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AdminSetAccountStatusHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository userRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminSetAccountStatusHandler(
      ObjectMapper mapper, UserRepository userRepository, OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.userRepository = userRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_SET_ACCOUNT_STATUS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    AccountStatusUpdate payload =
        ProtocolValidator.decodePayload(mapper, request, AccountStatusUpdate.class);

    if (payload == null || payload.status() == null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INVALID_REQUEST, "status is required");
    }

    long userId = payload.userId();
    Optional<User> userOpt = userRepository.findById(userId);
    if (userOpt.isEmpty()) {
      return new ResponseEnvelope(requestId, false, null, ErrorCode.NOT_FOUND, "User not found");
    }

    User user = userOpt.get();
    if (user.accountStatus() == AccountStatus.DELETED || user.deletedAt() != null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.CONFLICT, "Cannot change status of a deleted account");
    }

    if (payload.status() == AccountStatus.LOCKED) {
      userRepository.lock(userId);
      if (sessionRegistry != null) {
        // Tell an online user why the session ends, then close it.
        AccountStatusEvent statusEvent =
            new AccountStatusEvent(userId, AccountStatus.LOCKED, OffsetDateTime.now());
        sessionRegistry.sendToUser(
            userId,
            new EventEnvelope(
                UUID.randomUUID().toString(),
                MessageType.ACCOUNT_STATUS_CHANGED,
                mapper.valueToTree(statusEvent)));
        sessionRegistry.disconnectUser(userId);
      }
    } else if (payload.status() == AccountStatus.ACTIVE) {
      userRepository.unlock(userId);
    }

    Optional<User> updatedUserOpt = userRepository.findById(userId);
    if (updatedUserOpt.isEmpty()) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INTERNAL_ERROR, "Failed to retrieve updated user");
    }

    User updatedUser = updatedUserOpt.get();
    PresenceStatus presence =
        (sessionRegistry != null && sessionRegistry.isUserOnline(updatedUser.userId()))
            ? PresenceStatus.ONLINE
            : PresenceStatus.OFFLINE;

    UserSummary summary =
        new UserSummary(
            updatedUser.userId(),
            updatedUser.username(),
            updatedUser.fullName(),
            updatedUser.accountStatus(),
            presence);

    UserAccountDetail detail =
        new UserAccountDetail(
            summary,
            updatedUser.email(),
            updatedUser.address(),
            updatedUser.dateOfBirth(),
            updatedUser.gender(),
            updatedUser.role(),
            updatedUser.createdAt(),
            updatedUser.updatedAt());

    AdminUserInfo adminUserInfo = new AdminUserInfo(detail);
    return new ResponseEnvelope(requestId, true, mapper.valueToTree(adminUserInfo), null, null);
  }
}
