package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.admin.network.SocketClient;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.statistics.FriendStatistic;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.PresenceStatus;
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

class FriendStatsPanelTest {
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
  void showsNoSampleStatisticsWhenDisconnected() throws Exception {
    FriendStatsPanel panel = onEdt(() -> new FriendStatsPanel((SocketClient) null));

    assertEquals(0, onEdt(() -> panel.getFriendStatsTable().getRowCount()));
    assertTrue(onEdt(() -> panel.getFooterSummaryLabel().getText()).contains("Not connected"));
    assertFalse(onEdt(() -> panel.getNextPageButton().isEnabled()));
  }

  @Test
  void loadsAndRendersFriendStatisticsFromLiveSocket() throws Exception {
    startServer(req -> page(req, 0, 1, 1, stat(101L, "alice", 7, 24)));

    FriendStatsPanel panel = onEdt(() -> new FriendStatsPanel(socketClient));

    waitFor(() -> rowCount(panel) == 1);
    assertEquals("@alice", onEdt(() -> panel.getFriendStatsTable().getValueAt(0, 0)));
    assertEquals("7 friends", onEdt(() -> panel.getFriendStatsTable().getValueAt(0, 3)));
    assertEquals("24 network reach", onEdt(() -> panel.getFriendStatsTable().getValueAt(0, 4)));
    assertEquals("Page 1 / 1", onEdt(() -> panel.getPageLabel().getText()));
  }

  @Test
  void requestsTheNextPageWithTheSameFilters() throws Exception {
    List<JsonNode> requests = new CopyOnWriteArrayList<>();
    startServer(
        req -> {
          requests.add(req.data());
          int pageNo = req.data().path("page").path("page").asInt();
          return page(req, pageNo, 2, 21, stat(300L + pageNo, "user" + pageNo, pageNo, 0));
        });

    FriendStatsPanel panel = onEdt(() -> new FriendStatsPanel(socketClient));
    waitFor(() -> "Page 1 / 2".equals(label(panel)));
    assertFalse(onEdt(() -> panel.getPrevPageButton().isEnabled()));

    onEdt(
        () -> {
          panel.getNextPageButton().doClick();
          return null;
        });

    waitFor(() -> "Page 2 / 2".equals(label(panel)));
    assertEquals("@user1", onEdt(() -> panel.getFriendStatsTable().getValueAt(0, 0)));
    assertFalse(onEdt(() -> panel.getNextPageButton().isEnabled()));
    JsonNode second = requests.get(requests.size() - 1);
    assertEquals(1, second.path("page").path("page").asInt());
    assertEquals(FriendStatsPanel.PAGE_SIZE, second.path("page").path("size").asInt());
    assertEquals("name", second.path("sort").path("field").asText());
  }

  private ResponseEnvelope page(
      RequestEnvelope req, int page, int totalPages, long totalItems, FriendStatistic stat) {
    PageResult<FriendStatistic> result =
        new PageResult<>(List.of(stat), page, FriendStatsPanel.PAGE_SIZE, totalItems, totalPages);
    return new ResponseEnvelope(req.requestId(), true, mapper.valueToTree(result), null, null);
  }

  private static FriendStatistic stat(long id, String username, int direct, int second) {
    UserSummary summary =
        new UserSummary(id, username, "Name " + id, AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    return new FriendStatistic(summary, OffsetDateTime.now(), direct, second);
  }

  // waitFor evaluates its condition on the EDT, so these read the components directly.
  private static int rowCount(FriendStatsPanel panel) {
    return panel.getFriendStatsTable().getRowCount();
  }

  private static String label(FriendStatsPanel panel) {
    return panel.getPageLabel().getText();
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
    Object[] result = new Object[1];
    Exception[] error = new Exception[1];
    SwingUtilities.invokeAndWait(
        () -> {
          try {
            result[0] = action.call();
          } catch (Exception e) {
            error[0] = e;
          }
        });
    if (error[0] != null) throw error[0];
    @SuppressWarnings("unchecked")
    T value = (T) result[0];
    return value;
  }

  private static void waitFor(BooleanSupplier condition) throws Exception {
    long deadline = System.currentTimeMillis() + 5000;
    while (System.currentTimeMillis() < deadline) {
      boolean[] met = new boolean[1];
      SwingUtilities.invokeAndWait(() -> met[0] = condition.getAsBoolean());
      if (met[0]) return;
      Thread.sleep(25);
    }
    fail("condition not met within 5 seconds");
  }
}
