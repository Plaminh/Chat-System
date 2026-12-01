package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.admin.SpamReportUpdate;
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
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class AdminUpdateSpamReportHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final SpamReportRepository spamReports;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public AdminUpdateSpamReportHandler(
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
    return ActionType.ADMIN_UPDATE_SPAM_REPORT;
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

    SpamReportUpdate update =
        ProtocolValidator.decodePayload(mapper, request, SpamReportUpdate.class);
    String normalizedNote = normalizeNote(update.resolutionNote());

    Optional<SpamReport> existing = spamReports.findById(update.spamReportId());
    if (existing.isEmpty()) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Spam report not found");
    }

    boolean updated =
        spamReports.updateReview(
            update.spamReportId(), update.status(), session.getUserId(), normalizedNote);
    if (!updated) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Spam report not found");
    }

    Optional<SpamReport> reloaded = spamReports.findById(update.spamReportId());
    if (reloaded.isEmpty()) {
      return SocialSummarySupport.error(
          request, ErrorCode.INTERNAL_ERROR, "Failed to reload updated spam report");
    }

    SpamReportInfo info = AdminListSpamReportsHandler.toInfo(reloaded.get(), sessions);
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(info), null, null);
  }

  private static String normalizeNote(String resolutionNote) {
    if (resolutionNote == null) {
      return null;
    }
    String trimmed = resolutionNote.strip();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
