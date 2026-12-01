package com.chat.server.service;

import com.chat.common.dto.writing.WritingAssistRequest;
import com.chat.common.enums.WritingAssistMode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class WritingAssistanceClient {
  private static final int MAX_INPUT_LENGTH = 4000;

  private final ObjectMapper mapper;
  private final HttpClient httpClient;
  private final String apiKey;
  private final String endpoint;
  private final String model;

  public WritingAssistanceClient(
      ObjectMapper mapper,
      @Value("${chat.writing-assistance.api-key:}") String apiKey,
      @Value("${chat.writing-assistance.endpoint:https://api.openai.com/v1/chat/completions}")
          String endpoint,
      @Value("${chat.writing-assistance.model:gpt-4o-mini}") String model) {
    this.mapper = mapper;
    this.apiKey = apiKey;
    this.endpoint = endpoint;
    this.model = model;
    this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  }

  public boolean isConfigured() {
    return apiKey != null && !apiKey.isBlank();
  }

  public String generate(WritingAssistRequest request) {
    String draft = request.draft() == null ? "" : request.draft().strip();
    String instruction = request.instruction() == null ? "" : request.instruction().strip();
    if (draft.length() > MAX_INPUT_LENGTH || instruction.length() > MAX_INPUT_LENGTH) {
      throw new IllegalArgumentException("draft and instruction must not exceed 4000 characters");
    }

    ObjectNode payload = mapper.createObjectNode();
    payload.put("model", model);
    ArrayNode messages = payload.putArray("messages");
    messages.addObject().put("role", "system").put("content", systemPrompt(request.mode()));
    ObjectNode userMessage = messages.addObject();
    userMessage.put("role", "user");
    userMessage.put("content", userPrompt(request.mode(), draft, instruction));

    HttpRequest httpRequest;
    try {
      httpRequest =
          HttpRequest.newBuilder(URI.create(endpoint))
              .timeout(Duration.ofSeconds(45))
              .header("Authorization", "Bearer " + apiKey)
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
              .build();
    } catch (IOException | IllegalArgumentException exception) {
      throw new IllegalStateException("Writing-assistance request could not be created", exception);
    }

    try {
      HttpResponse<String> response =
          httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        throw new IllegalStateException(
            "Writing-assistance provider returned HTTP " + response.statusCode());
      }
      JsonNode body = mapper.readTree(response.body());
      String suggestion = body.path("choices").path(0).path("message").path("content").asText("");
      if (suggestion.isBlank()) {
        throw new IllegalStateException("Writing-assistance provider returned no suggestion");
      }
      return suggestion.strip();
    } catch (IOException exception) {
      throw new IllegalStateException("Writing-assistance provider request failed", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(
          "Writing-assistance provider request was interrupted", exception);
    }
  }

  private static String systemPrompt(WritingAssistMode mode) {
    return mode == WritingAssistMode.SUGGEST
        ? "Write one concise, natural chat message. Return only the message text."
        : "Revise the user's chat draft for clarity and tone. Preserve its meaning and return only"
            + " the revised message.";
  }

  private static String userPrompt(WritingAssistMode mode, String draft, String instruction) {
    StringBuilder prompt = new StringBuilder();
    if (mode == WritingAssistMode.SUGGEST) {
      prompt.append("Draft or context: ").append(draft.isBlank() ? "(none)" : draft);
    } else {
      prompt.append("Draft: ").append(draft);
    }
    if (!instruction.isBlank()) {
      prompt.append("\nAdditional instruction: ").append(instruction);
    }
    return prompt.toString();
  }
}
