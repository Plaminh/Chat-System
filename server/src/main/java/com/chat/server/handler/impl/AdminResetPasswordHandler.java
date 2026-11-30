package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminPasswordResetRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.User;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Component;

@Component
public class AdminResetPasswordHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository userRepository;

  public AdminResetPasswordHandler(ObjectMapper mapper, UserRepository userRepository) {
    this.mapper = mapper;
    this.userRepository = userRepository;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_RESET_PASSWORD;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    AdminPasswordResetRequest payload =
        ProtocolValidator.decodePayload(mapper, request, AdminPasswordResetRequest.class);

    if (payload == null || payload.newPassword() == null || payload.newPassword().length() < 6) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "newPassword must be at least 6 characters");
    }

    long userId = payload.userId();
    Optional<User> userOpt = userRepository.findById(userId);
    if (userOpt.isEmpty()) {
      return new ResponseEnvelope(requestId, false, null, ErrorCode.NOT_FOUND, "User not found");
    }

    User user = userOpt.get();
    if (user.accountStatus() == AccountStatus.DELETED || user.deletedAt() != null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.CONFLICT, "Cannot reset password for deleted account");
    }

    String passwordHash = BCrypt.hashpw(payload.newPassword(), BCrypt.gensalt());
    boolean updated = userRepository.updatePasswordHash(userId, passwordHash);
    if (!updated) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INTERNAL_ERROR, "Failed to update password hash");
    }

    return new ResponseEnvelope(requestId, true, mapper.createObjectNode(), null, null);
  }
}
