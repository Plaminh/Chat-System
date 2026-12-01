package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportCreateRequest;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionHandler;
import com.chat.server.handler.impl.AdminListSpamReportsHandler;
import com.chat.server.handler.impl.CreateSpamReportHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({
  ProtocolConfig.class,
  OnlineSessionRegistry.class,
  CreateSpamReportHandler.class,
  AdminListSpamReportsHandler.class
})
class SpamReportHandlersIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired ConversationRepository conversations;
  @Autowired MessageRepository messages;
  @Autowired CreateSpamReportHandler createReport;
  @Autowired AdminListSpamReportsHandler listReports;

  @Test
  void receivedMessageAllowsReportAndAdminCanSeeItInTheReportList() {
    inRollback(
        () -> {
          long reporterId = newUser("u10Reporter");
          long reportedId = newUser("u10Reported");
          long adminId = newUser("u10Admin", UserRole.ADMIN);
          long conversationId = conversations.createDirect(reporterId, reportedId);
          messages.insertPlain(conversationId, reportedId, "unsolicited message");

          ResponseEnvelope created =
              call(
                  createReport,
                  ActionType.CREATE_SPAM_REPORT,
                  new SpamReportCreateRequest(
                      reportedId, null, "Repeated unsolicited messages"),
                  userSession(reporterId));
          assertTrue(created.success(), () -> String.valueOf(created.message()));
          SpamReportInfo info = decode(created, SpamReportInfo.class);
          assertEquals(reporterId, info.reporter().userId());
          assertEquals(reportedId, info.reportedUser().userId());
          assertEquals(SpamReportStatus.PENDING, info.status());

          PageResult<SpamReportInfo> page =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          null,
                          null,
                          null,
                          new SortSpec("createdAt", SortDirection.DESC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertTrue(
              page.items().stream()
                  .anyMatch(report -> report.spamReportId() == info.spamReportId()));
        });
  }

  @Test
  void reportWithoutReceivingAMessageIsUnauthorized() {
    inRollback(
        () -> {
          long reporterId = newUser("u10NoMessageReporter");
          long reportedId = newUser("u10NoMessageReported");

          ResponseEnvelope response =
              call(
                  createReport,
                  ActionType.CREATE_SPAM_REPORT,
                  new SpamReportCreateRequest(reportedId, null, "No prior message"),
                  userSession(reporterId));

          assertEquals(ErrorCode.UNAUTHORIZED, response.errorCode());
        });
  }

  private ResponseEnvelope call(
      ActionHandler handler, ActionType action, Object payload, SessionContext session) {
    try {
      return handler.handle(
          new RequestEnvelope("u10-request", action, mapper.valueToTree(payload)), session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> T decode(ResponseEnvelope response, Class<T> type) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(response.data(), type);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> PageResult<T> decodePage(ResponseEnvelope response, Class<T> itemType) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(
          response.data(), mapper.getTypeFactory().constructParametricType(PageResult.class, itemType));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private SessionContext userSession(long userId) {
    return session(userId, UserRole.USER);
  }

  private SessionContext adminSession(long userId) {
    return session(userId, UserRole.ADMIN);
  }

  private SessionContext session(long userId, UserRole role) {
    SessionContext session = new SessionContext("u10-" + userId);
    session.authenticate(userId, "user" + userId, role);
    return session;
  }
}
