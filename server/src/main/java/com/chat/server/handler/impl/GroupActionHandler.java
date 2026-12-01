package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.encryption.EncryptionAlgorithms;
import com.chat.common.dto.encryption.GroupKeyEpochInfo;
import com.chat.common.dto.encryption.GroupKeyEnvelopeRequest;
import com.chat.common.dto.encryption.GroupKeyRotationRequest;
import com.chat.common.dto.encryption.PublicKeyDirectoryRequest;
import com.chat.common.dto.encryption.PublicKeyInfo;
import com.chat.common.dto.encryption.RecipientKeyEnvelope;
import com.chat.common.dto.encryption.RegisterPublicKeyRequest;
import com.chat.common.dto.event.GroupKeyRotationEvent;
import com.chat.common.dto.event.GroupMembershipEvent;
import com.chat.common.dto.event.GroupRoleEvent;
import com.chat.common.dto.group.CreateGroupRequest;
import com.chat.common.dto.group.GroupInfo;
import com.chat.common.dto.group.GroupMemberInfo;
import com.chat.common.dto.group.GroupMemberTarget;
import com.chat.common.dto.group.GroupMembersRequest;
import com.chat.common.dto.group.GroupRoleUpdateRequest;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.dto.group.RenameGroupRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupMembershipChangeType;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.MessageType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.ConversationKeyVersion;
import com.chat.server.model.MemberView;
import com.chat.server.model.User;
import com.chat.server.model.UserPublicKey;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserPublicKeyRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** PostgreSQL-backed group, membership, and client-side encryption protocol actions. */
@Component
public class GroupActionHandler implements ActionHandler {
  private static final List<ActionType> ACTIONS =
      List.of(
          ActionType.CREATE_GROUP,
          ActionType.GET_GROUP,
          ActionType.LIST_GROUPS,
          ActionType.RENAME_GROUP,
          ActionType.ADD_GROUP_MEMBERS,
          ActionType.REMOVE_GROUP_MEMBER,
          ActionType.LEAVE_GROUP,
          ActionType.UPDATE_GROUP_MEMBER_ROLE,
          ActionType.REGISTER_PUBLIC_KEY,
          ActionType.GET_PUBLIC_KEY_DIRECTORY,
          ActionType.ROTATE_GROUP_KEY,
          ActionType.GET_GROUP_KEY_ENVELOPE);

  private final ObjectMapper mapper;
  private final ConversationRepository conversations;
  private final ConversationMemberRepository members;
  private final ConversationKeyRepository conversationKeys;
  private final UserPublicKeyRepository publicKeys;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public GroupActionHandler(
      ObjectMapper mapper,
      ConversationRepository conversations,
      ConversationMemberRepository members,
      ConversationKeyRepository conversationKeys,
      UserPublicKeyRepository publicKeys,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.conversations = conversations;
    this.members = members;
    this.conversationKeys = conversationKeys;
    this.publicKeys = publicKeys;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return null;
  }

  @Override
  public List<ActionType> actions() {
    return ACTIONS;
  }

  @Override
  @Transactional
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

    return switch (request.action()) {
      case CREATE_GROUP -> createGroup(request, session);
      case GET_GROUP -> getGroup(request, session);
      case LIST_GROUPS -> listGroups(request, session);
      case RENAME_GROUP -> renameGroup(request, session);
      case ADD_GROUP_MEMBERS -> addMembers(request, session);
      case REMOVE_GROUP_MEMBER -> removeMember(request, session);
      case LEAVE_GROUP -> leaveGroup(request, session);
      case UPDATE_GROUP_MEMBER_ROLE -> updateRole(request, session);
      case REGISTER_PUBLIC_KEY -> registerPublicKey(request, session);
      case GET_PUBLIC_KEY_DIRECTORY -> getPublicKeyDirectory(request);
      case ROTATE_GROUP_KEY -> rotateGroupKey(request, session);
      case GET_GROUP_KEY_ENVELOPE -> getGroupKeyEnvelope(request, session);
      default -> SocialSummarySupport.error(
          request, ErrorCode.UNSUPPORTED_OPERATION, "Unsupported group action");
    };
  }

  private ResponseEnvelope createGroup(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    CreateGroupRequest payload =
        ProtocolValidator.decodePayload(mapper, request, CreateGroupRequest.class);
    long creatorId = session.getUserId();
    if (payload.initialMemberUserIds().contains(creatorId)) {
      return error(request, ErrorCode.VALIDATION_FAILED, "The creator must not be listed as a member");
    }
    List<Long> recipientIds = new ArrayList<>(payload.initialMemberUserIds());
    recipientIds.add(creatorId);
    ResponseEnvelope userError = validateActiveUsers(request, recipientIds);
    if (userError != null) {
      return userError;
    }
    if (payload.encryptionEnabled()
        && publicKeys.findActive(recipientIds).size() != recipientIds.size()) {
      return error(
          request,
          ErrorCode.ENCRYPTION_REQUIRED,
          "Every group member must register an encryption key before creating an encrypted group");
    }

    long groupId =
        conversations.createGroup(payload.name(), creatorId, payload.encryptionEnabled());
    members.addOrReactivate(groupId, creatorId, GroupRole.ADMIN);
    for (long userId : payload.initialMemberUserIds()) {
      members.addOrReactivate(groupId, userId, GroupRole.MEMBER);
    }
    conversations.touch(groupId);
    GroupInfo result = groupInfo(groupId);
    publishMembershipEvents(
        groupId,
        recipientIds,
        payload.initialMemberUserIds(),
        GroupMembershipChangeType.ADDED);
    if (payload.encryptionEnabled()) {
      publishRotationRequired(groupId, 1, recipientIds);
    }
    return success(request, result);
  }

  private ResponseEnvelope getGroup(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupTarget payload = ProtocolValidator.decodePayload(mapper, request, GroupTarget.class);
    Conversation group = conversations.findById(payload.groupId()).orElse(null);
    if (group == null || group.type() != ConversationType.GROUP) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (members.findActive(group.conversationId(), session.getUserId()).isEmpty()) {
      return error(request, ErrorCode.INVALID_MEMBERSHIP, "Active group membership is required");
    }
    return success(request, groupInfo(group.conversationId()));
  }

  private ResponseEnvelope listGroups(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    PageRequest payload = ProtocolValidator.decodePayload(mapper, request, PageRequest.class);
    PageResult<Conversation> found = conversations.findGroupsForUser(session.getUserId(), payload);
    List<GroupInfo> items =
        found.items().stream().map(group -> groupInfo(group.conversationId())).toList();
    return success(
        request,
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages()));
  }

  private ResponseEnvelope renameGroup(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    RenameGroupRequest payload =
        ProtocolValidator.decodePayload(mapper, request, RenameGroupRequest.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!isAdmin(payload.groupId(), session.getUserId())) {
      return error(request, ErrorCode.INVALID_GROUP_ROLE, "Only group administrators can rename a group");
    }
    String name = payload.name().trim();
    if (name.length() > 100) {
      return error(request, ErrorCode.VALIDATION_FAILED, "Group name must be at most 100 characters");
    }
    conversations.renameGroup(payload.groupId(), name);
    return success(request, groupInfo(payload.groupId()));
  }

  private ResponseEnvelope addMembers(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupMembersRequest payload =
        ProtocolValidator.decodePayload(mapper, request, GroupMembersRequest.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!isAdmin(payload.groupId(), session.getUserId())) {
      return error(request, ErrorCode.INVALID_GROUP_ROLE, "Only group administrators can add members");
    }
    ResponseEnvelope userError = validateActiveUsers(request, payload.userIds());
    if (userError != null) {
      return userError;
    }
    if (payload.userIds().stream()
        .anyMatch(userId -> members.findActive(payload.groupId(), userId).isPresent())) {
      return error(request, ErrorCode.CONFLICT, "A selected user is already an active group member");
    }
    List<Long> previousIds = members.findActiveMemberIds(payload.groupId());
    for (long userId : payload.userIds()) {
      members.addOrReactivate(payload.groupId(), userId, GroupRole.MEMBER);
    }
    conversations.touch(payload.groupId());
    List<Long> recipients = union(previousIds, payload.userIds());
    publishMembershipEvents(
        payload.groupId(), recipients, payload.userIds(), GroupMembershipChangeType.ADDED);
    requireRotationAfterMembershipChange(group, recipients);
    return success(request, groupInfo(payload.groupId()));
  }

  private ResponseEnvelope removeMember(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupMemberTarget payload =
        ProtocolValidator.decodePayload(mapper, request, GroupMemberTarget.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!isAdmin(payload.groupId(), session.getUserId())) {
      return error(request, ErrorCode.INVALID_GROUP_ROLE, "Only group administrators can remove members");
    }
    if (payload.userId() == session.getUserId()) {
      return error(request, ErrorCode.CONFLICT, "Use LEAVE_GROUP to remove yourself");
    }
    var target = members.findActive(payload.groupId(), payload.userId()).orElse(null);
    if (target == null) {
      return error(request, ErrorCode.NOT_FOUND, "Active group member was not found");
    }
    if (target.role() == GroupRole.ADMIN && members.countActiveAdmins(payload.groupId()) <= 1) {
      return error(request, ErrorCode.CONFLICT, "A group must have at least one administrator");
    }
    List<Long> previousIds = members.findActiveMemberIds(payload.groupId());
    members.markLeft(payload.groupId(), payload.userId());
    conversations.touch(payload.groupId());
    List<Long> recipients = union(previousIds, List.of(payload.userId()));
    publishMembershipEvents(
        payload.groupId(),
        recipients,
        List.of(payload.userId()),
        GroupMembershipChangeType.REMOVED);
    requireRotationAfterMembershipChange(group, members.findActiveMemberIds(payload.groupId()));
    return success(request, groupInfo(payload.groupId()));
  }

  private ResponseEnvelope leaveGroup(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupTarget payload = ProtocolValidator.decodePayload(mapper, request, GroupTarget.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    var current = members.findActive(payload.groupId(), session.getUserId()).orElse(null);
    if (current == null) {
      return error(request, ErrorCode.INVALID_MEMBERSHIP, "Active group membership is required");
    }
    if (current.role() == GroupRole.ADMIN && members.countActiveAdmins(payload.groupId()) <= 1) {
      return error(request, ErrorCode.CONFLICT, "Assign another administrator before leaving");
    }
    List<Long> previousIds = members.findActiveMemberIds(payload.groupId());
    members.markLeft(payload.groupId(), session.getUserId());
    conversations.touch(payload.groupId());
    publishMembershipEvents(
        payload.groupId(),
        previousIds,
        List.of(session.getUserId()),
        GroupMembershipChangeType.LEFT);
    requireRotationAfterMembershipChange(group, members.findActiveMemberIds(payload.groupId()));
    return success(request, mapper.createObjectNode());
  }

  private ResponseEnvelope updateRole(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupRoleUpdateRequest payload =
        ProtocolValidator.decodePayload(mapper, request, GroupRoleUpdateRequest.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!isAdmin(payload.groupId(), session.getUserId())) {
      return error(request, ErrorCode.INVALID_GROUP_ROLE, "Only group administrators can change roles");
    }
    var target = members.findActive(payload.groupId(), payload.userId()).orElse(null);
    if (target == null) {
      return error(request, ErrorCode.NOT_FOUND, "Active group member was not found");
    }
    if (target.role() == payload.role()) {
      return success(request, groupInfo(payload.groupId()));
    }
    if (target.role() == GroupRole.ADMIN
        && payload.role() == GroupRole.MEMBER
        && members.countActiveAdmins(payload.groupId()) <= 1) {
      return error(request, ErrorCode.CONFLICT, "A group must have at least one administrator");
    }
    members.updateRole(payload.groupId(), payload.userId(), payload.role());
    conversations.touch(payload.groupId());
    GroupRoleEvent roleEvent =
        new GroupRoleEvent(
            payload.groupId(),
            summary(users.findById(payload.userId()).orElseThrow()),
            payload.role(),
            OffsetDateTime.now());
    EventEnvelope event =
        new EventEnvelope(
            UUID.randomUUID().toString(), MessageType.GROUP_ROLE_CHANGED, mapper.valueToTree(roleEvent));
    publishToActiveMembers(payload.groupId(), event);
    return success(request, groupInfo(payload.groupId()));
  }

  private ResponseEnvelope registerPublicKey(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    RegisterPublicKeyRequest payload =
        ProtocolValidator.decodePayload(mapper, request, RegisterPublicKeyRequest.class);
    long userId = session.getUserId();
    int currentVersion = publicKeys.findLatestVersion(userId);
    if (payload.keyVersion() != currentVersion + 1) {
      return error(request, ErrorCode.CONFLICT, "Public-key versions must increase by one");
    }
    if (currentVersion > 0 && !members.findActiveEncryptedGroupIds(userId).isEmpty()) {
      return error(
          request,
          ErrorCode.KEY_ROTATION_REQUIRED,
          "Leave encrypted groups before replacing your public key");
    }
    publicKeys.retireActive(userId);
    long keyId = publicKeys.insert(userId, payload.keyVersion(), payload.publicKey());
    UserPublicKey key = publicKeys.findById(keyId).orElseThrow();
    return success(request, toPublicKeyInfo(key));
  }

  private ResponseEnvelope getPublicKeyDirectory(RequestEnvelope request)
      throws ProtocolValidationException {
    PublicKeyDirectoryRequest payload =
        ProtocolValidator.decodePayload(mapper, request, PublicKeyDirectoryRequest.class);
    List<UserPublicKey> found = publicKeys.findActive(payload.userIds());
    if (found.size() != payload.userIds().size()) {
      return error(request, ErrorCode.NOT_FOUND, "One or more users have no registered public key");
    }
    return success(request, found.stream().map(this::toPublicKeyInfo).toList());
  }

  private ResponseEnvelope rotateGroupKey(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupKeyRotationRequest payload =
        ProtocolValidator.decodePayload(mapper, request, GroupKeyRotationRequest.class);
    Conversation group = lockGroup(payload.groupId());
    if (group == null) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!group.encryptionEnabled()) {
      return error(request, ErrorCode.ENCRYPTION_REQUIRED, "Group encryption is not enabled");
    }
    if (members.findActive(payload.groupId(), session.getUserId()).isEmpty()) {
      return error(request, ErrorCode.INVALID_MEMBERSHIP, "Active group membership is required");
    }
    if (!isAdmin(payload.groupId(), session.getUserId())) {
      return error(request, ErrorCode.INVALID_GROUP_ROLE, "Only group administrators can rotate the group key");
    }
    int expectedVersion = conversationKeys.findLatestVersionNumber(payload.groupId()) + 1;
    if (payload.keyVersion() != expectedVersion) {
      return error(request, ErrorCode.CONFLICT, "The requested group-key version is stale");
    }
    List<Long> activeMemberIds = members.findActiveMemberIds(payload.groupId());
    List<UserPublicKey> activeKeys = publicKeys.findActive(activeMemberIds);
    if (activeKeys.size() != activeMemberIds.size()) {
      return error(request, ErrorCode.ENCRYPTION_REQUIRED, "Every active member must have a public key");
    }
    Map<Long, UserPublicKey> byId =
        activeKeys.stream().collect(Collectors.toMap(UserPublicKey::userPublicKeyId, Function.identity()));
    Set<Long> suppliedIds =
        payload.recipientEnvelopes().stream()
            .map(RecipientKeyEnvelope::recipientPublicKeyId)
            .collect(Collectors.toSet());
    if (suppliedIds.size() != byId.size() || !byId.keySet().equals(suppliedIds)) {
      return error(
          request,
          ErrorCode.CONFLICT,
          "A key envelope is required for every active member's current public key");
    }

    conversationKeys.retireActiveVersions(payload.groupId());
    long epochId = conversationKeys.insertVersion(payload.groupId(), payload.keyVersion());
    for (RecipientKeyEnvelope envelope : payload.recipientEnvelopes()) {
      if (!EncryptionAlgorithms.KEY_ENVELOPE.equals(envelope.envelopeAlgorithm())) {
        return error(request, ErrorCode.VALIDATION_FAILED, "Unsupported key-envelope algorithm");
      }
      conversationKeys.insertEnvelope(
          epochId,
          envelope.recipientPublicKeyId(),
          envelope.encapsulatedKey(),
          envelope.encryptedGroupKey());
    }
    conversations.touch(payload.groupId());
    ConversationKeyVersion version = conversationKeys.findVersion(payload.groupId(), payload.keyVersion())
        .orElseThrow();
    GroupKeyEpochInfo result =
        new GroupKeyEpochInfo(
            version.conversationKeyVersionId(),
            version.conversationId(),
            version.keyVersion(),
            version.encryptionAlgorithm(),
            version.createdAt(),
            version.retiredAt());
    publishRotationRequired(payload.groupId(), payload.keyVersion(), activeMemberIds);
    return success(request, result);
  }

  private ResponseEnvelope getGroupKeyEnvelope(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    GroupKeyEnvelopeRequest payload =
        ProtocolValidator.decodePayload(mapper, request, GroupKeyEnvelopeRequest.class);
    Conversation group = conversations.findById(payload.groupId()).orElse(null);
    if (group == null || group.type() != ConversationType.GROUP) {
      return error(request, ErrorCode.NOT_FOUND, "Group was not found");
    }
    if (!group.encryptionEnabled()) {
      return error(request, ErrorCode.ENCRYPTION_REQUIRED, "Group encryption is not enabled");
    }
    if (members.findActive(payload.groupId(), session.getUserId()).isEmpty()) {
      return error(request, ErrorCode.INVALID_MEMBERSHIP, "Active group membership is required");
    }
    var envelope =
        conversationKeys
            .findEnvelopeForUser(payload.groupId(), payload.keyVersion(), session.getUserId())
            .orElse(null);
    if (envelope == null) {
      return error(request, ErrorCode.NOT_FOUND, "Recipient key envelope was not found");
    }
    return success(
        request,
        new RecipientKeyEnvelope(
            envelope.recipientPublicKeyId(),
            envelope.envelopeAlgorithm(),
            envelope.encapsulatedKey(),
            envelope.encryptedGroupKey()));
  }

  private ResponseEnvelope validateActiveUsers(RequestEnvelope request, List<Long> userIds) {
    List<User> found = users.findByIds(userIds);
    for (User user : found) {
      if (user.role() != com.chat.common.enums.UserRole.USER
          || user.accountStatus() != AccountStatus.ACTIVE) {
        return error(request, ErrorCode.NOT_FOUND, "One or more active users were not found");
      }
    }
    if (found.size() != userIds.size()) {
      return error(request, ErrorCode.NOT_FOUND, "One or more active users were not found");
    }
    return null;
  }

  private Conversation lockGroup(long groupId) {
    return conversations.lockGroup(groupId).orElse(null);
  }

  private boolean isAdmin(long groupId, long userId) {
    return members
        .findActive(groupId, userId)
        .map(member -> member.role() == GroupRole.ADMIN)
        .orElse(false);
  }

  private GroupInfo groupInfo(long groupId) {
    Conversation group =
        conversations
            .findById(groupId)
            .orElseThrow(() -> new IllegalStateException("Group disappeared during request"));
    List<GroupMemberInfo> groupMembers =
        members.findActiveMembers(groupId).stream().map(this::toMemberInfo).toList();
    return new GroupInfo(
        group.conversationId(),
        group.name(),
        group.ownerUserId(),
        group.encryptionEnabled(),
        groupMembers,
        group.createdAt(),
        group.updatedAt());
  }

  private GroupMemberInfo toMemberInfo(MemberView member) {
    return new GroupMemberInfo(
        SocialSummarySupport.toSummary(member.user(), sessions), member.role(), member.joinedAt());
  }

  private PublicKeyInfo toPublicKeyInfo(UserPublicKey key) {
    return new PublicKeyInfo(
        key.userPublicKeyId(),
        key.userId(),
        key.keyVersion(),
        key.keyAlgorithm(),
        key.publicKeyFormat(),
        key.publicKey(),
        key.createdAt(),
        key.retiredAt());
  }

  private com.chat.common.dto.user.UserSummary summary(User user) {
    return SocialSummarySupport.toSummary(user, sessions);
  }

  private void requireRotationAfterMembershipChange(Conversation group, List<Long> recipientIds) {
    if (!group.encryptionEnabled()) {
      return;
    }
    conversationKeys.retireActiveVersions(group.conversationId());
    int requiredVersion = conversationKeys.findLatestVersionNumber(group.conversationId()) + 1;
    publishRotationRequired(group.conversationId(), requiredVersion, recipientIds);
  }

  private void publishMembershipEvents(
      long groupId,
      List<Long> recipients,
      List<Long> changedUserIds,
      GroupMembershipChangeType change) {
    OffsetDateTime now = OffsetDateTime.now();
    for (long changedUserId : changedUserIds) {
      User user = users.findById(changedUserId).orElseThrow();
      EventEnvelope event =
          new EventEnvelope(
              UUID.randomUUID().toString(),
              MessageType.GROUP_MEMBERSHIP_CHANGED,
              mapper.valueToTree(
                  new GroupMembershipEvent(groupId, summary(user), change, now)));
      publishToUsers(recipients, event);
    }
  }

  private void publishRotationRequired(long groupId, int requiredVersion, List<Long> recipients) {
    EventEnvelope event =
        new EventEnvelope(
            UUID.randomUUID().toString(),
            MessageType.GROUP_KEY_ROTATION_REQUIRED,
            mapper.valueToTree(
                new GroupKeyRotationEvent(groupId, requiredVersion, OffsetDateTime.now())));
    publishToUsers(recipients, event);
  }

  private void publishToActiveMembers(long groupId, EventEnvelope event) {
    publishToUsers(members.findActiveMemberIds(groupId), event);
  }

  private void publishToUsers(List<Long> userIds, EventEnvelope event) {
    List<Long> recipients = List.copyOf(userIds);
    SocialSummarySupport.afterCommit(() -> sessions.sendToUsers(recipients, event));
  }

  private static List<Long> union(List<Long> first, List<Long> second) {
    Set<Long> union = new LinkedHashSet<>(first);
    union.addAll(second);
    return new ArrayList<>(union);
  }

  private ResponseEnvelope success(RequestEnvelope request, Object data) {
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(data), null, null);
  }

  private static ResponseEnvelope error(RequestEnvelope request, ErrorCode code, String message) {
    return SocialSummarySupport.error(request, code, message);
  }
}
