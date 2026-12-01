package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportCreateRequest;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.SpamReport;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.SpamReportRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CreateSpamReportHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final MessageRepository messages;
  private final SpamReportRepository spamReports;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public CreateSpamReportHandler(
      ObjectMapper mapper,
      MessageRepository messages,
      SpamReportRepository spamReports,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.messages = messages;
    this.spamReports = spamReports;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.CREATE_SPAM_REPORT;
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

    SpamReportCreateRequest payload =
        ProtocolValidator.decodePayload(mapper, request, SpamReportCreateRequest.class);
    var reportedUser = users.findById(payload.reportedUserId()).orElse(null);
    if (reportedUser == null || reportedUser.accountStatus() == AccountStatus.DELETED) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Reported user was not found");
    }
    if (!messages.hasReceivedMessageFrom(session.getUserId(), payload.reportedUserId())) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.UNAUTHORIZED,
          "A report is allowed only after receiving a message from this user");
    }

    long reportId =
        spamReports.insert(
            session.getUserId(),
            payload.reportedUserId(),
            payload.messageId(),
            payload.reason());
    SpamReport report =
        spamReports
            .findById(reportId)
            .orElseThrow(() -> new IllegalStateException("Created spam report was not found"));
    return new ResponseEnvelope(
        request.requestId(), true, mapper.valueToTree(toInfo(report)), null, null);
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
