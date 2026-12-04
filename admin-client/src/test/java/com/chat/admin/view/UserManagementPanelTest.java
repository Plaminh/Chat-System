package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.admin.network.SocketClient;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.Gender;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserManagementPanelTest {
  private final ObjectMapper mapper =
      new ObjectMapper()
          .registerModule(new JavaTimeModule())
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
  private ServerSocket serverSocket;
  private SocketClient socketClient;

  @BeforeEach
  void setUp() throws Exception {
    serverSocket = new ServerSocket(0);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (socketClient != null) socketClient.close();
    if (serverSocket != null) serverSocket.close();
  }

  @Test
  void showsNoSampleUsersWhenDisconnected() throws Exception {
    UserManagementPanel panel = onEdt(() -> new UserManagementPanel((SocketClient) null));

    assertEquals(0, onEdt(() -> panel.getUserTable().getRowCount()));
    assertTrue(onEdt(() -> panel.getCountSummaryLabel().getText()).contains("Not connected"));
    assertFalse(onEdt(() -> panel.getNextPageButton().isEnabled()));
  }

  @Test
  void loadsAndRendersUsersFromLiveSocket() throws Exception {
    startServer(req -> page(req, 0, 1, 1, user(101L, "alice")));

    UserManagementPanel panel = onEdt(() -> new UserManagementPanel(socketClient));

    waitFor(() -> rowCount(panel) == 1);
    assertEquals("101", onEdt(() -> panel.getUserTable().getValueAt(0, 0)));
    assertEquals("Female", onEdt(() -> panel.getUserTable().getValueAt(0, 4)));
    assertEquals("Active", onEdt(() -> panel.getUserTable().getValueAt(0, 8)));
    assertEquals("Page 1 / 1", onEdt(() -> panel.getPageLabel().getText()));
  }

  @Test
  void rendersDeletedStatusDisablesLifecycleActionsFiltersDeletedAndMapsNullGenderToOther()
      throws Exception {
    List<String> requestedStatuses = new CopyOnWriteArrayList<>();
    startServer(
        req -> {
          requestedStatuses.add(req.data().path("accountStatus").asText(""));
          AdminUserInfo deletedUser = user(102L, "erin", AccountStatus.DELETED, null);
          return page(req, 0, 1, 1, deletedUser);
        });

    UserManagementPanel panel = onEdt(() -> new UserManagementPanel(socketClient));
    waitFor(() -> rowCount(panel) == 1);

    assertEquals("Other", onEdt(() -> panel.getUserTable().getValueAt(0, 4)));
    assertEquals("Deleted", onEdt(() -> panel.getUserTable().getValueAt(0, 8)));
    assertFalse(onEdt(() -> panel.getLockToggleButton().isEnabled()));
    assertFalse(onEdt(() -> panel.getResetPasswordButton().isEnabled()));
    assertFalse(onEdt(() -> panel.getDeleteButton().isEnabled()));

    onEdt(
        () -> {
          panel.getStatusCombo().setSelectedItem("Deleted");
          return null;
        });

    waitFor(() -> requestedStatuses.contains("DELETED"));
  }

  @Test
  void requestsTheNextPageAndDisablesNavigationAtTheEnds() throws Exception {
    List<Integer> requestedPages = new CopyOnWriteArrayList<>();
    startServer(
        req -> {
          JsonNode page = req.data().path("page");
          requestedPages.add(page.path("page").asInt());
          assertEquals(UserManagementPanel.PAGE_SIZE, page.path("size").asInt());
          int pageNo = page.path("page").asInt();
          return page(req, pageNo, 2, 21, user(200L + pageNo, "user" + pageNo));
        });

    UserManagementPanel panel = onEdt(() -> new UserManagementPanel(socketClient));
    waitFor(() -> "Page 1 / 2".equals(label(panel)));
    assertFalse(onEdt(() -> panel.getPrevPageButton().isEnabled()));
    assertTrue(onEdt(() -> panel.getNextPageButton().isEnabled()));

    onEdt(
        () -> {
          panel.getNextPageButton().doClick();
          return null;
        });

    waitFor(() -> "Page 2 / 2".equals(label(panel)));
    assertEquals(List.of(0, 1), requestedPages);
    assertEquals("201", onEdt(() -> panel.getUserTable().getValueAt(0, 0)));
    assertTrue(onEdt(() -> panel.getPrevPageButton().isEnabled()));
    assertFalse(onEdt(() -> panel.getNextPageButton().isEnabled()));
  }

  private ResponseEnvelope page(
      RequestEnvelope req, int page, int totalPages, long totalItems, AdminUserInfo user) {
    PageResult<AdminUserInfo> result =
        new PageResult<>(
            List.of(user), page, UserManagementPanel.PAGE_SIZE, totalItems, totalPages);
    return new ResponseEnvelope(req.requestId(), true, mapper.valueToTree(result), null, null);
  }

  private static AdminUserInfo user(long id, String username) {
    return user(id, username, AccountStatus.ACTIVE, Gender.FEMALE);
  }

  private static AdminUserInfo user(
      long id, String username, AccountStatus status, Gender gender) {
    return new AdminUserInfo(
        new UserAccountDetail(
            new UserSummary(id, username, "Name " + id, status, PresenceStatus.OFFLINE),
            username + "@example.com",
            "Hanoi",
            LocalDate.of(2001, 5, 20),
            gender,
            UserRole.USER,
            OffsetDateTime.now().minusDays(10),
            OffsetDateTime.now()));
  }

  private static int rowCount(UserManagementPanel panel) {
    try {
      return onEdt(() -> panel.getUserTable().getRowCount());
    } catch (Exception e) {
      return -1;
    }
  }

  private static String label(UserManagementPanel panel) {
    try {
      return onEdt(() -> panel.getPageLabel().getText());
    } catch (Exception e) {
      return "";
    }
  }

  private void startServer(Function<RequestEnvelope, ResponseEnvelope> responder) throws Exception {
    Thread thread =
        new Thread(
            () -> {
              try (Socket socket = serverSocket.accept();
                  BufferedReader in =
                      new BufferedReader(
                          new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                  BufferedWriter out =
                      new BufferedWriter(
                          new OutputStreamWriter(
                              socket.getOutputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                  RequestEnvelope req = mapper.readValue(line, RequestEnvelope.class);
                  ResponseEnvelope res = responder.apply(req);
                  out.write(mapper.writeValueAsString(res));
                  out.newLine();
                  out.flush();
                }
              } catch (Exception ignored) {
              }
            });
    thread.setDaemon(true);
    thread.start();
    socketClient = new SocketClient();
    socketClient.connect("127.0.0.1", serverSocket.getLocalPort());
  }

  private static <T> T onEdt(Callable<T> action) throws Exception {
    if (SwingUtilities.isEventDispatchThread()) {
      return action.call();
    }
    final Object[] ref = new Object[1];
    final Throwable[] ex = new Throwable[1];
    SwingUtilities.invokeAndWait(
        () -> {
          try {
            ref[0] = action.call();
          } catch (Throwable t) {
            ex[0] = t;
          }
        });
    if (ex[0] != null) {
      if (ex[0] instanceof Exception e) throw e;
      throw new RuntimeException(ex[0]);
    }
    @SuppressWarnings("unchecked")
    T val = (T) ref[0];
    return val;
  }

  private static void waitFor(BooleanSupplier condition) throws Exception {
    long deadline = System.currentTimeMillis() + 2000;
    while (!condition.getAsBoolean() && System.currentTimeMillis() < deadline) {
      Thread.sleep(25);
    }
    assertTrue(condition.getAsBoolean());
  }
}
