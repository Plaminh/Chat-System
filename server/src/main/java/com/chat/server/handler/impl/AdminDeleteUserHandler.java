package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.event.AccountStatusEvent;
import com.chat.common.dto.event.GroupKeyRotationEvent;
import com.chat.common.dto.event.GroupMembershipEvent;
import com.chat.common.dto.event.GroupRoleEvent;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupMembershipChangeType;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.User;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminDeleteUserHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository userRepository;
  private final ConversationRepository conversationRepository;
  private final ConversationMemberRepository memberRepository;
  private final ConversationKeyRepository conversationKeyRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminDeleteUserHandler(
      ObjectMapper mapper,
      UserRepository userRepository,
      ConversationRepository conversationRepository,
      ConversationMemberRepository memberRepository,
      ConversationKeyRepository conversationKeyRepository,
      OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.userRepository = userRepository;
    this.conversationRepository = conversationRepository;
    this.memberRepository = memberRepository;
    this.conversationKeyRepository = conversationKeyRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_DELETE_USER;
  }

  @Override
  @Transactional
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

    User deletedUser = userRepository.findById(userId).orElse(user);
    removeFromActiveGroups(deletedUser);

    if (sessionRegistry != null) {
      AccountStatusEvent statusEvent =
          new AccountStatusEvent(userId, AccountStatus.DELETED, OffsetDateTime.now());
      EventEnvelope event =
          new EventEnvelope(
              UUID.randomUUID().toString(),
              MessageType.ACCOUNT_STATUS_CHANGED,
              mapper.valueToTree(statusEvent));
      SocialSummarySupport.afterCommit(
          () -> {
            sessionRegistry.sendToUser(userId, event);
            sessionRegistry.disconnectUser(userId);
          });
    }

    return new ResponseEnvelope(requestId, true, mapper.createObjectNode(), null, null);
  }

  private void removeFromActiveGroups(User deletedUser) {
    long userId = deletedUser.userId();
    List<Long> groupIds = memberRepository.findActiveGroupIds(userId);
    if (groupIds == null || groupIds.isEmpty()) {
      return;
    }

    OffsetDateTime now = OffsetDateTime.now();
    UserSummary deletedSummary =
        new UserSummary(
            deletedUser.userId(),
            deletedUser.username(),
            deletedUser.fullName(),
            AccountStatus.DELETED,
            PresenceStatus.OFFLINE);

    for (long groupId : groupIds) {
      Conversation group = conversationRepository.lockGroup(groupId).orElse(null);
      if (group == null || !memberRepository.markLeft(groupId, userId)) {
        continue;
      }

      List<Long> remainingMemberIds = List.copyOf(memberRepository.findActiveMemberIds(groupId));
      if (!remainingMemberIds.isEmpty() && memberRepository.countActiveAdmins(groupId) == 0) {
        long nextAdminId = remainingMemberIds.get(0);
        memberRepository.updateRole(groupId, nextAdminId, GroupRole.ADMIN);
        userRepository
            .findById(nextAdminId)
            .ifPresent(
                promotedUser -> {
                  UserSummary promotedSummary =
                      sessionRegistry != null
                          ? SocialSummarySupport.toSummary(promotedUser, sessionRegistry)
                          : new UserSummary(
                              promotedUser.userId(),
                              promotedUser.username(),
                              promotedUser.fullName(),
                              promotedUser.accountStatus(),
                              PresenceStatus.OFFLINE);
                  EventEnvelope roleEvent =
                      new EventEnvelope(
                          UUID.randomUUID().toString(),
                          MessageType.GROUP_ROLE_CHANGED,
                          mapper.valueToTree(
                              new GroupRoleEvent(groupId, promotedSummary, GroupRole.ADMIN, now)));
                  publishToUsers(remainingMemberIds, roleEvent);
                });
      }

      conversationRepository.touch(groupId);

      if (!remainingMemberIds.isEmpty()) {
        EventEnvelope membershipEvent =
            new EventEnvelope(
                UUID.randomUUID().toString(),
                MessageType.GROUP_MEMBERSHIP_CHANGED,
                mapper.valueToTree(
                    new GroupMembershipEvent(
                        groupId, deletedSummary, GroupMembershipChangeType.REMOVED, now)));
        publishToUsers(remainingMemberIds, membershipEvent);

        if (group.encryptionEnabled()) {
          conversationKeyRepository.retireActiveVersions(groupId);
          int requiredVersion = conversationKeyRepository.findLatestVersionNumber(groupId) + 1;
          EventEnvelope rotationEvent =
              new EventEnvelope(
                  UUID.randomUUID().toString(),
                  MessageType.GROUP_KEY_ROTATION_REQUIRED,
                  mapper.valueToTree(new GroupKeyRotationEvent(groupId, requiredVersion, now)));
          publishToUsers(remainingMemberIds, rotationEvent);
        }
      }
    }
  }

  private void publishToUsers(List<Long> userIds, EventEnvelope event) {
    if (sessionRegistry == null || userIds.isEmpty()) {
      return;
    }
    List<Long> recipients = List.copyOf(userIds);
    SocialSummarySupport.afterCommit(() -> sessionRegistry.sendToUsers(recipients, event));
  }
}
