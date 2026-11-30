package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminUpdateUserRequest;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.user.UpdateProfileRequest;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.User;
import com.chat.server.model.UserProfile;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class AdminUpdateUserHandler implements ActionHandler {
  private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

  private final ObjectMapper mapper;
  private final UserRepository userRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminUpdateUserHandler(
      ObjectMapper mapper, UserRepository userRepository, OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.userRepository = userRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_UPDATE_USER;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    AdminUpdateUserRequest payload =
        ProtocolValidator.decodePayload(mapper, request, AdminUpdateUserRequest.class);

    if (payload == null || payload.profile() == null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INVALID_REQUEST, "profile is required");
    }

    UpdateProfileRequest profile = payload.profile();
    if (profile.email() == null || !EMAIL_PATTERN.matcher(profile.email()).matches()) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "email must be a valid email address");
    }

    Optional<User> existingUserOpt = userRepository.findById(payload.userId());
    if (existingUserOpt.isEmpty()) {
      return new ResponseEnvelope(requestId, false, null, ErrorCode.NOT_FOUND, "User not found");
    }

    if (userRepository.existsByEmail(profile.email(), payload.userId())) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.ALREADY_EXISTS, "Email already exists");
    }

    UserProfile updatedModel =
        new UserProfile(
            profile.fullName(),
            profile.email(),
            profile.address(),
            profile.dateOfBirth(),
            profile.gender());

    if (payload.role() != null) {
      userRepository.updateProfileAndRole(payload.userId(), updatedModel, payload.role());
    } else {
      userRepository.updateProfile(payload.userId(), updatedModel);
    }

    Optional<User> userOpt = userRepository.findById(payload.userId());
    if (userOpt.isEmpty()) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INTERNAL_ERROR, "Failed to retrieve updated user");
    }

    User user = userOpt.get();
    PresenceStatus presence =
        (sessionRegistry != null && sessionRegistry.isUserOnline(user.userId()))
            ? PresenceStatus.ONLINE
            : PresenceStatus.OFFLINE;

    UserSummary summary =
        new UserSummary(
            user.userId(), user.username(), user.fullName(), user.accountStatus(), presence);

    UserAccountDetail detail =
        new UserAccountDetail(
            summary,
            user.email(),
            user.address(),
            user.dateOfBirth(),
            user.gender(),
            user.role(),
            user.createdAt(),
            user.updatedAt());

    AdminUserInfo adminUserInfo = new AdminUserInfo(detail);
    return new ResponseEnvelope(requestId, true, mapper.valueToTree(adminUserInfo), null, null);
  }
}
