package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminGroupFilter;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.group.GroupInfo;
import com.chat.common.dto.group.GroupMemberInfo;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.GroupOverview;
import com.chat.server.model.MemberView;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AdminListGroupsHandler implements ActionHandler {
  private static final List<String> ALLOWED_SORT_FIELDS = List.of("name", "createdAt");
  private static final Set<String> ALLOWED_SORT_SET = Set.copyOf(ALLOWED_SORT_FIELDS);

  private final ObjectMapper mapper;
  private final ConversationRepository conversations;
  private final ConversationMemberRepository members;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public AdminListGroupsHandler(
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
    return ActionType.ADMIN_LIST_GROUPS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = requireActiveAdmin(request, session, users);
    if (authError != null) {
      return authError;
    }

    AdminGroupFilter filter =
        ProtocolValidator.decodePayload(mapper, request, AdminGroupFilter.class);
    String sortField = filter.sort().field();
    if (!ALLOWED_SORT_SET.contains(sortField)) {
      throw new InvalidSortFieldException(sortField, ALLOWED_SORT_FIELDS);
    }

    String query = normalizeQuery(filter.query());
    PageResult<GroupOverview> found =
        conversations.findGroupsForAdmin(query, filter.sort(), filter.page());
    List<GroupInspection> items =
        found.items().stream()
            .map(
                overview ->
                    toInspection(
                        overview, members.findActiveMembers(overview.conversationId()), sessions))
            .toList();
    PageResult<GroupInspection> result =
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }

  static ResponseEnvelope requireActiveAdmin(
      RequestEnvelope request, SessionContext session, UserRepository users) {
    if (session == null || !session.isAuthenticated()) {
      return SocialSummarySupport.error(
          request, ErrorCode.UNAUTHENTICATED, "Authentication required");
    }
    if (!session.hasRole(UserRole.ADMIN)) {
      return SocialSummarySupport.error(
          request, ErrorCode.UNAUTHORIZED, "Admin privileges required");
    }
    return SocialSummarySupport.activeAccountError(request, users.findById(session.getUserId()));
  }

  static GroupInspection toInspection(
      GroupOverview overview, List<MemberView> activeMembers, OnlineSessionRegistry sessions) {
    List<GroupMemberInfo> memberInfos = toMemberInfos(activeMembers, sessions);
    GroupInfo info =
        new GroupInfo(
            overview.conversationId(),
            overview.name(),
            overview.ownerUserId(),
            overview.encryptionEnabled(),
            memberInfos,
            overview.createdAt(),
            overview.updatedAt());
    return new GroupInspection(info, memberInfos.size());
  }

  static GroupInspection toInspection(
      Conversation conversation, List<MemberView> activeMembers, OnlineSessionRegistry sessions) {
    List<GroupMemberInfo> memberInfos = toMemberInfos(activeMembers, sessions);
    GroupInfo info =
        new GroupInfo(
            conversation.conversationId(),
            conversation.name(),
            conversation.ownerUserId(),
            conversation.encryptionEnabled(),
            memberInfos,
            conversation.createdAt(),
            conversation.updatedAt());
    return new GroupInspection(info, memberInfos.size());
  }

  private static List<GroupMemberInfo> toMemberInfos(
      List<MemberView> activeMembers, OnlineSessionRegistry sessions) {
    return activeMembers.stream()
        .map(
            view ->
                new GroupMemberInfo(
                    SocialSummarySupport.toSummary(view.user(), sessions),
                    view.role(),
                    view.joinedAt()))
        .toList();
  }

  private static String normalizeQuery(String query) {
    if (query == null) {
      return null;
    }
    String stripped = query.strip();
    return stripped.isEmpty() ? null : stripped;
  }
}
