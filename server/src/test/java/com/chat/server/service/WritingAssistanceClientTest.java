package com.chat.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.writing.WritingAssistRequest;
import com.chat.common.enums.WritingAssistMode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class WritingAssistanceClientTest {
  @Test
  void sendsTheConfiguredDraftToTheOpenAiCompatibleProvider() throws Exception {
    AtomicReference<String> authorization = new AtomicReference<>();
    AtomicReference<String> requestBody = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/chat/completions",
        exchange -> {
          authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
          requestBody.set(
              new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] response =
              """
              {"choices":[{"message":{"content":"Hello, revised message."}}]}
              """
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, response.length);
          exchange.getResponseBody().write(response);
          exchange.close();
        });
    server.start();
    try {
      String endpoint = "http://localhost:" + server.getAddress().getPort() + "/chat/completions";
      WritingAssistanceClient client =
          new WritingAssistanceClient(new ObjectMapper(), "test-key", endpoint, "test-model");

      String result =
          client.generate(
              new WritingAssistRequest(WritingAssistMode.REVISE, "hello draft", "make it warm"));

      assertEquals("Hello, revised message.", result);
      assertEquals("Bearer test-key", authorization.get());
      assertTrue(requestBody.get().contains("\"model\":\"test-model\""));
      assertTrue(requestBody.get().contains("hello draft"));
      assertTrue(requestBody.get().contains("make it warm"));
    } finally {
      server.stop(0);
    }
  }
}
