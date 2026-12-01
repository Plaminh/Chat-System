package com.chat.user.controller;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.MessageHistoryRequest;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.chat.SendMessageRequest;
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
import com.chat.common.dto.group.CreateGroupRequest;
import com.chat.common.dto.group.GroupInfo;
import com.chat.common.dto.group.GroupMemberInfo;
import com.chat.common.dto.group.GroupMemberTarget;
import com.chat.common.dto.group.GroupMembersRequest;
import com.chat.common.dto.group.GroupRoleUpdateRequest;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.dto.group.RenameGroupRequest;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupRole;
import com.chat.user.crypto.GroupCryptoManager;
import com.chat.user.model.ChatMessage;
import com.chat.user.model.GroupConversation;
import com.chat.user.model.GroupMember;
import com.chat.user.model.UserProfile;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Client-side transport and cryptography for group chat actions. */
public final class GroupChatController {
  private static final int PAGE_SIZE = 100;

  private final SocketClient socket;
  private final long currentUserId;
  private final GroupCryptoManager crypto;
  private volatile int currentPublicKeyVersion;
  private CompletableFuture<Void> publicKeyRegistration;

  public GroupChatController(SocketClient socket, long currentUserId, GroupCryptoManager crypto) {
    this.socket = socket;
    this.currentUserId = currentUserId;
    this.crypto = crypto;
  }

  public synchronized CompletableFuture<Void> ensurePublicKeyRegistered() {
    if (publicKeyRegistration != null) {
      return publicKeyRegistration;
    }
    publicKeyRegistration = registerPublicKeyIfNeeded();
    publicKeyRegistration.whenComplete(
        (ignored, error) -> {
          if (error != null) {
            synchronized (GroupChatController.this) {
              publicKeyRegistration = null;
            }
          }
        });
    return publicKeyRegistration;
  }

  private CompletableFuture<Void> registerPublicKeyIfNeeded() {
    if (crypto == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("The local encryption-key vault is unavailable"));
    }
    byte[] localPublicKey;
    try {
      localPublicKey = crypto.publicKey();
    } catch (Exception exception) {
      return CompletableFuture.failedFuture(exception);
    }
    return requestList(
            ActionType.GET_PUBLIC_KEY_DIRECTORY,
            new PublicKeyDirectoryRequest(List.of(currentUserId)),
            PublicKeyInfo.class)
        .handle(
            (keys, error) -> {
              if (error == null) {
                PublicKeyInfo serverKey = keys.getFirst();
                if (!Arrays.equals(localPublicKey, serverKey.publicKey())) {
                  throw new CompletionException(
                      new IllegalStateException(
                          "The server key differs from the protected local key. Do not replace it; encrypted history may depend on the existing key."));
                }
                currentPublicKeyVersion = serverKey.keyVersion();
                return CompletableFuture.<Void>completedFuture(null);
              }
              Throwable cause = unwrap(error);
              if (!(cause instanceof ServerActionException serverError)
                  || serverError.errorCode() != ErrorCode.NOT_FOUND) {
                return CompletableFuture.<Void>failedFuture(cause);
              }
              return request(
                      ActionType.REGISTER_PUBLIC_KEY,
                      new RegisterPublicKeyRequest(
                          1,
                          EncryptionAlgorithms.PUBLIC_KEY,
                          EncryptionAlgorithms.PUBLIC_KEY_FORMAT,
                          localPublicKey),
                      PublicKeyInfo.class)
                  .thenApply(
                      registered -> {
                        currentPublicKeyVersion = registered.keyVersion();
                    return (Void) null;
                      });
            })
        .thenCompose(result -> result);
  }

  public CompletableFuture<List<GroupConversation>> listGroups() {
    return listGroupsPage(0, new ArrayList<>());
  }

  private CompletableFuture<List<GroupConversation>> listGroupsPage(
      int page, List<GroupConversation> collected) {
    return requestPage(ActionType.LIST_GROUPS, new PageRequest(page, PAGE_SIZE), GroupInfo.class)
        .thenCompose(
            result -> {
              result.items().stream().map(this::toGroupConversation).forEach(collected::add);
              return page + 1 < result.totalPages()
                  ? listGroupsPage(page + 1, collected)
                  : CompletableFuture.completedFuture(List.copyOf(collected));
            });
  }

  public CompletableFuture<GroupConversation> getGroup(long groupId) {
    return request(ActionType.GET_GROUP, new GroupTarget(groupId), GroupInfo.class)
        .thenApply(this::toGroupConversation);
  }

  public CompletableFuture<List<UserProfile>> searchUsers(String query) {
    String normalized = query == null ? "" : query.trim();
    if (normalized.isEmpty()) {
      return CompletableFuture.completedFuture(List.of());
    }
    return requestPage(
            ActionType.SEARCH_USERS,
            new UserSearchRequest(normalized, new PageRequest(0, PAGE_SIZE)),
            UserSummary.class)
        .thenApply(page -> page.items().stream().map(this::toProfile).toList());
  }

  public CompletableFuture<GroupConversation> createGroup(
      String name, List<UserProfile> selectedMembers, boolean encrypted) {
    List<Long> memberIds =
        selectedMembers.stream().map(UserProfile::userId).distinct().toList();
    if (memberIds.isEmpty() || memberIds.stream().anyMatch(id -> id <= 0)) {
      return CompletableFuture.<GroupConversation>failedFuture(
          new IllegalArgumentException("Select at least one valid group member"));
    }
    CompletableFuture<Void> keyReady =
        encrypted ? ensurePublicKeyRegistered() : CompletableFuture.completedFuture(null);
    return keyReady.thenCompose(
        ignored ->
            request(
                    ActionType.CREATE_GROUP,
                    new CreateGroupRequest(name, memberIds, encrypted),
                    GroupInfo.class)
                .thenApply(this::toGroupConversation));
  }

  public CompletableFuture<GroupConversation> renameGroup(long groupId, String name) {
    return request(ActionType.RENAME_GROUP, new RenameGroupRequest(groupId, name), GroupInfo.class)
        .thenApply(this::toGroupConversation);
  }

  public CompletableFuture<GroupConversation> addMembers(
      long groupId, List<UserProfile> selectedMembers) {
    List<Long> ids = selectedMembers.stream().map(UserProfile::userId).distinct().toList();
    if (ids.isEmpty() || ids.stream().anyMatch(id -> id <= 0)) {
      return CompletableFuture.<GroupConversation>failedFuture(
          new IllegalArgumentException("Select at least one valid group member"));
    }
    return request(
            ActionType.ADD_GROUP_MEMBERS,
            new GroupMembersRequest(groupId, ids),
            GroupInfo.class)
        .thenApply(this::toGroupConversation);
  }

  public CompletableFuture<GroupConversation> removeMember(long groupId, long userId) {
    return request(
            ActionType.REMOVE_GROUP_MEMBER,
            new GroupMemberTarget(groupId, userId),
            GroupInfo.class)
        .thenApply(this::toGroupConversation);
  }

  public CompletableFuture<GroupConversation> updateRole(
      long groupId, long userId, GroupRole role) {
    return request(
            ActionType.UPDATE_GROUP_MEMBER_ROLE,
            new GroupRoleUpdateRequest(groupId, userId, role),
            GroupInfo.class)
        .thenApply(this::toGroupConversation);
  }

  public CompletableFuture<Void> leaveGroup(long groupId) {
    return requestEmpty(ActionType.LEAVE_GROUP, new GroupTarget(groupId));
  }

  public CompletableFuture<List<ChatMessage>> loadMessages(long groupId) {
    return requestPage(
            ActionType.LIST_MESSAGES,
            new MessageHistoryRequest(groupId, new PageRequest(0, PAGE_SIZE)),
            MessageInfo.class)
        .thenCompose(
            page -> {
              CompletableFuture<Void> ready = CompletableFuture.completedFuture(null);
              for (MessageInfo message : page.items()) {
                if (message.encryptedContent() != null) {
                  ready =
                      ready.thenCompose(
                          ignored ->
                              ensureGroupKey(
                                  groupId, message.encryptedContent().keyVersion()));
                }
              }
              return ready.thenApply(
                  ignored -> {
                    List<ChatMessage> messages = new ArrayList<>();
                    for (int i = page.items().size() - 1; i >= 0; i--) {
                      messages.add(toChatMessage(groupId, page.items().get(i)));
                    }
                    return messages;
                  });
            });
  }

  public CompletableFuture<ChatMessage> sendMessage(long groupId, String body, boolean encrypted) {
    try {
      SendMessageRequest request;
      if (encrypted) {
        if (crypto == null) {
          return CompletableFuture.failedFuture(
              new IllegalStateException("The local encryption-key vault is unavailable"));
        }
        int version = crypto.latestGroupKeyVersion(groupId);
        if (version <= 0) {
          return CompletableFuture.failedFuture(
              new IllegalStateException("The encrypted group key has not been installed"));
        }
        request = new SendMessageRequest(groupId, null, crypto.encryptMessage(groupId, version, body));
      } else {
        request = new SendMessageRequest(groupId, body, null);
      }
      return request(ActionType.SEND_MESSAGE, request, MessageInfo.class)
          .thenApply(message -> toChatMessage(groupId, message));
    } catch (Exception exception) {
      return CompletableFuture.failedFuture(exception);
    }
  }

  public ChatMessage toChatMessage(long groupId, MessageInfo info) {
    String content = info.body();
    if (info.encryptedContent() != null) {
      try {
        content = crypto.decryptMessage(groupId, info.encryptedContent());
      } catch (Exception exception) {
        content = "[Unable to decrypt this message with the local group key]";
      }
    }
    return new ChatMessage(
        Long.toString(info.messageId()),
        info.sender() == null ? "unknown" : info.sender().username(),
        content == null ? "[Message unavailable]" : content,
        info.createdAt().toLocalDateTime(),
        false,
        info.recalledAt() != null);
  }

  public CompletableFuture<ChatMessage> decodeMessage(long groupId, MessageInfo info) {
    if (info.encryptedContent() == null) {
      return CompletableFuture.completedFuture(toChatMessage(groupId, info));
    }
    return ensureGroupKey(groupId, info.encryptedContent().keyVersion())
        .thenApply(ignored -> toChatMessage(groupId, info));
  }

  public CompletableFuture<Void> handleRotationRequired(GroupKeyRotationEvent event) {
    if (crypto == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("The local encryption-key vault is unavailable"));
    }
    return getGroup(event.groupId())
        .thenCompose(
            group -> {
              return ensureGroupKey(event.groupId(), event.requiredKeyVersion())
                  .handle(
                      (ignored, error) -> {
                        if (error == null) {
                          return CompletableFuture.<Void>completedFuture(null);
                        }
                        Throwable cause = unwrap(error);
                        if (!(cause instanceof ServerActionException serverError)
                            || serverError.errorCode() != ErrorCode.NOT_FOUND) {
                          return CompletableFuture.<Void>failedFuture(cause);
                        }
                        if (!isCurrentUserAdmin(group)) {
                          return CompletableFuture.<Void>completedFuture(null);
                        }
                        List<Long> memberIds =
                            group.members().stream().map(member -> member.user().userId()).toList();
                        return requestList(
                                ActionType.GET_PUBLIC_KEY_DIRECTORY,
                                new PublicKeyDirectoryRequest(memberIds),
                                PublicKeyInfo.class)
                            .thenCompose(
                                directory ->
                                    rotateGroupKey(
                                        event.groupId(),
                                        event.requiredKeyVersion(),
                                        directory));
                      })
                  .thenCompose(result -> result);
            });
  }

  private CompletableFuture<Void> ensureGroupKey(long groupId, int version) {
    if (crypto == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("The local encryption-key vault is unavailable"));
    }
    if (crypto.hasGroupKey(groupId, version)) {
      return CompletableFuture.completedFuture(null);
    }
    if (currentPublicKeyVersion <= 0) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("The local public key is not registered"));
    }
    return request(
            ActionType.GET_GROUP_KEY_ENVELOPE,
            new GroupKeyEnvelopeRequest(groupId, version),
            RecipientKeyEnvelope.class)
        .thenApply(
            envelope -> {
              try {
                crypto.openEnvelope(
                    envelope, groupId, version, currentUserId, currentPublicKeyVersion);
                return null;
              } catch (Exception exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private CompletableFuture<Void> rotateGroupKey(
      long groupId, int version, List<PublicKeyInfo> directory) {
    try {
      byte[] groupKey = new byte[32];
      new java.security.SecureRandom().nextBytes(groupKey);
      List<RecipientKeyEnvelope> envelopes =
          directory.stream()
              .map(
                  key -> {
                    try {
                      return crypto.createEnvelope(
                          key.publicKey(),
                          key.publicKeyId(),
                          groupId,
                          version,
                          key.userId(),
                          key.keyVersion(),
                          groupKey);
                    } catch (Exception exception) {
                      throw new CompletionException(exception);
                    }
                  })
              .toList();
      return request(
              ActionType.ROTATE_GROUP_KEY,
              new GroupKeyRotationRequest(
                  groupId,
                  version,
                  EncryptionAlgorithms.MESSAGE,
                  envelopes),
              GroupKeyEpochInfo.class)
          .thenApply(
              ignored -> {
                try {
                  crypto.storeGroupKey(groupId, version, groupKey);
                  return (Void) null;
                } catch (Exception exception) {
                  throw new CompletionException(exception);
                }
              })
          .whenComplete((ignored, error) -> Arrays.fill(groupKey, (byte) 0));
    } catch (Exception exception) {
      return CompletableFuture.failedFuture(exception);
    }
  }

  private boolean isCurrentUserAdmin(GroupConversation group) {
    return group.members().stream()
        .anyMatch(
            member ->
                member.user().userId() == currentUserId && member.role() == GroupMember.Role.ADMIN);
  }

  public void replaceGroup(GroupConversation target, GroupConversation source) {
    target.updateFrom(source);
  }

  public void changeVaultPassword(char[] newPassword) {
    if (crypto == null) {
      Arrays.fill(newPassword, '\0');
      throw new IllegalStateException("The local encryption-key vault is unavailable");
    }
    try {
      crypto.changeVaultPassword(newPassword);
    } catch (IOException | GeneralSecurityException exception) {
      throw new IllegalStateException("Could not update the local encryption-key vault", exception);
    }
  }

  private GroupConversation toGroupConversation(GroupInfo info) {
    List<GroupMember> groupMembers =
        info.members().stream().map(this::toGroupMember).toList();
    return new GroupConversation(
        Long.toString(info.groupId()), info.name(), groupMembers, List.of(), info.encryptionEnabled());
  }

  private GroupMember toGroupMember(GroupMemberInfo info) {
    return new GroupMember(
        toProfile(info.user()),
        info.role() == GroupRole.ADMIN ? GroupMember.Role.ADMIN : GroupMember.Role.MEMBER);
  }

  private UserProfile toProfile(UserSummary user) {
    return new UserProfile(
        user.username(),
        user.fullName(),
        user.username() + "@local.invalid",
        "",
        LocalDate.of(2000, 1, 1),
        "Not specified",
        user.userId());
  }

  private <T> CompletableFuture<T> request(ActionType action, Object payload, Class<T> type) {
    return socket
        .sendAsyncConnecting(action, payload)
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                ErrorCode code = response == null ? null : response.errorCode();
                String message =
                    response != null && response.message() != null
                        ? response.message()
                        : "The server rejected the group request.";
                throw new CompletionException(new ServerActionException(code, message));
              }
              try {
                return socket.decodeData(response.data(), type);
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private <T> CompletableFuture<PageResult<T>> requestPage(
      ActionType action, Object payload, Class<T> itemType) {
    return socket
        .sendAsyncConnecting(action, payload)
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                ErrorCode code = response == null ? null : response.errorCode();
                String message =
                    response != null && response.message() != null
                        ? response.message()
                        : "The server rejected the group request.";
                throw new CompletionException(new ServerActionException(code, message));
              }
              try {
                return socket.decodePage(response.data(), itemType);
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private <T> CompletableFuture<List<T>> requestList(
      ActionType action, Object payload, Class<T> itemType) {
    return socket
        .sendAsyncConnecting(action, payload)
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                ErrorCode code = response == null ? null : response.errorCode();
                String message =
                    response != null && response.message() != null
                        ? response.message()
                        : "The server rejected the group request.";
                throw new CompletionException(new ServerActionException(code, message));
              }
              try {
                return socket.decodeList(response.data(), itemType);
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private CompletableFuture<Void> requestEmpty(ActionType action, Object payload) {
    return socket
        .sendAsyncConnecting(action, payload)
        .thenApply(
            response -> {
              if (response == null || !response.success()) {
                ErrorCode code = response == null ? null : response.errorCode();
                String message =
                    response != null && response.message() != null
                        ? response.message()
                        : "The server rejected the group request.";
                throw new CompletionException(new ServerActionException(code, message));
              }
              return null;
            });
  }

  private static Throwable unwrap(Throwable error) {
    Throwable current = error;
    while ((current instanceof CompletionException || current instanceof java.util.concurrent.ExecutionException)
        && current.getCause() != null) {
      current = current.getCause();
    }
    return current;
  }

  public static final class ServerActionException extends RuntimeException {
    private final ErrorCode errorCode;

    public ServerActionException(ErrorCode errorCode, String message) {
      super(message);
      this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
      return errorCode;
    }
  }
}
