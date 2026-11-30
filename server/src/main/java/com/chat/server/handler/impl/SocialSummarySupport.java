package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.model.FriendRequest;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import java.util.Optional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

final class SocialSummarySupport {
  private SocialSummarySupport() {}

  static ResponseEnvelope requireUserRole(RequestEnvelope request, SessionContext session) {
    if (session == null || !session.isAuthenticated()) {
      return error(request, ErrorCode.UNAUTHENTICATED, "Authentication required");
    }
    if (!session.hasRole(UserRole.USER)) {
      return error(request, ErrorCode.UNAUTHORIZED, "User privileges required");
    }
    return null;
  }

  static ResponseEnvelope activeAccountError(RequestEnvelope request, Optional<User> account) {
    if (account.isEmpty()) {
      return error(request, ErrorCode.NOT_FOUND, "Account was not found");
    }
    AccountStatus status = account.orElseThrow().accountStatus();
    if (status == AccountStatus.LOCKED) {
      return error(request, ErrorCode.ACCOUNT_LOCKED, "Account is locked");
    }
    if (status == AccountStatus.DELETED) {
      return error(request, ErrorCode.ACCOUNT_DELETED, "Account is deleted");
    }
    return null;
  }

  static UserSummary toSummary(User user, OnlineSessionRegistry sessions) {
    return new UserSummary(
        user.userId(),
        user.username(),
        user.fullName(),
        user.accountStatus(),
        presence(user.userId(), sessions));
  }

  static UserSummary toSummary(UserBrief brief, OnlineSessionRegistry sessions) {
    return new UserSummary(
        brief.userId(),
        brief.username(),
        brief.fullName(),
        brief.accountStatus(),
        presence(brief.userId(), sessions));
  }

  static FriendRequestInfo toFriendRequestInfo(
      FriendRequest request, User sender, User receiver, OnlineSessionRegistry sessions) {
    return new FriendRequestInfo(
        request.friendRequestId(),
        toSummary(sender, sessions),
        toSummary(receiver, sessions),
        request.status(),
        request.createdAt(),
        request.respondedAt());
  }

  static PresenceStatus presence(long userId, OnlineSessionRegistry sessions) {
    return sessions.isUserOnline(userId) ? PresenceStatus.ONLINE : PresenceStatus.OFFLINE;
  }

  static ResponseEnvelope error(RequestEnvelope request, ErrorCode code, String message) {
    return new ResponseEnvelope(request.requestId(), false, null, code, message);
  }

  static void afterCommit(Runnable action) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      action.run();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            action.run();
          }
        });
  }
}
