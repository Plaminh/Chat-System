package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.common.PageResult;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.SpamReport;
import com.chat.server.repository.SpamReportRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AdminListSpamReportsHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final SpamReportRepository spamReports;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public AdminListSpamReportsHandler(
      ObjectMapper mapper,
      SpamReportRepository spamReports,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.spamReports = spamReports;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_LIST_SPAM_REPORTS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    if (session == null || !session.isAuthenticated()) {
      return SocialSummarySupport.error(
          request, ErrorCode.UNAUTHENTICATED, "Authentication required");
    }
    if (!session.hasRole(UserRole.ADMIN)) {
      return SocialSummarySupport.error(
          request, ErrorCode.UNAUTHORIZED, "Admin privileges required");
    }
    ResponseEnvelope accountError =
        SocialSummarySupport.activeAccountError(request, users.findById(session.getUserId()));
    if (accountError != null) {
      return accountError;
    }

    SpamReportFilter filter =
        ProtocolValidator.decodePayload(mapper, request, SpamReportFilter.class);
    PageResult<SpamReport> found =
        spamReports.findForAdmin(
            filter.dateRange(),
            filter.reportedUsername(),
            filter.status(),
            filter.sort(),
            filter.page());
    List<SpamReportInfo> items = found.items().stream().map(this::toInfo).toList();
    PageResult<SpamReportInfo> result =
        new PageResult<>(
            items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }

  private SpamReportInfo toInfo(SpamReport report) {
    return new SpamReportInfo(
        report.spamReportId(),
        report.reporter() == null
            ? null
            : SocialSummarySupport.toSummary(report.reporter(), sessions),
        report.reportedUser() == null
            ? null
            : SocialSummarySupport.toSummary(report.reportedUser(), sessions),
        report.messageId(),
        report.reason(),
        report.status(),
        report.reviewedBy() == null
            ? null
            : SocialSummarySupport.toSummary(report.reviewedBy(), sessions),
        report.resolutionNote(),
        report.createdAt(),
        report.resolvedAt());
  }
}
