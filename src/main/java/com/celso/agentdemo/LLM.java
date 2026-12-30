package com.celso.agentdemo;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;

import java.util.LinkedHashMap;
import java.util.Map;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.util.List;

/**
 * Sends chat messages to a local {@code llama-server}.
 * The client preserves message roles and accepts only completed replies.
 * The caller can use a template if a request raises {@link IllegalStateException}.
 */
public class LLM {

    /** Absolute URI of the chat completions endpoint. */
    private final URI endpoint;

    /** Creates a client for {@code http://localhost:8080}. */
    public LLM() {
        this(URI.create("http://localhost:8080"));
    }

    /**
     * Resolves {@code /v1/chat/completions} against a server address.
     *
     * @param server base URI including the scheme, host and port
     */
    LLM(URI server) {
        this.endpoint = server.resolve("/v1/chat/completions");
    }


    /** Shared client with a five-second connection timeout. */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
            
    /** JSON mapper for chat requests, responses and lead profiles. */
    private final ObjectMapper mapper = new ObjectMapper();
    
    

	/**
	 * Requests a plain-text reply with a limit of 96 generated tokens.
	 *
	 * @param messages conversation in the order the model should read it
	 * @return the first complete reply with surrounding whitespace removed
	 * @throws IllegalStateException if the request fails or the reply is empty,
	 *         truncated or malformed
	 */
	public String generateResponse(List<Message> messages) {

	    return chat(messages, 96, null);
	}
	
	
	/**
	 * Requests one profile using the lead schema and a 192-token limit.
	 * The response must contain one JSON value that passes {@link LeadProfile}
	 * validation. Extra JSON after the profile is rejected.
	 *
	 * @param messages instructions and business context for the model
	 * @return validated priorities, interests and opening question
	 * @throws IllegalStateException if the request fails or the reply cannot
	 *         be read as a complete profile
	 */
	LeadProfile generateProfile(List<Message> messages) {

	    String json = chat(messages, 192, profileFormat());

	    try {
		LeadProfile profile = mapper
		        .readerFor(LeadProfile.class)
		        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		        .readValue(json);

		if (profile == null) {
		    throw new IllegalStateException("Empty profile.");
		}

		return profile;

	    } catch (IOException e) {
		throw new IllegalStateException(
		        "Invalid or incomplete profile.", e);
	    }
	}
	

	/**
	 * Sends one non-streaming request with a 120-second request timeout.
	 * If interrupted, the client restores the thread's interrupt flag before
	 * reporting the failure.
	 *
	 * @param messages ordered conversation
	 * @param maxTokens upper bound on generated tokens
	 * @param format value of {@code response_format}, or {@code null} for plain text
	 * @return content of the first completed choice
	 * @throws IllegalStateException on a communication failure, timeout,
	 *         interruption, HTTP status other than 200 or invalid reply
	 */
	private String chat(
		List<Message> messages,
		int maxTokens,
		Map<String, ?> format
	) {

	    String requestBody = buildRequestBody(messages, maxTokens, format);


	    try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(endpoint)
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "llama-server returned HTTP " + response.statusCode()
                );
            }
            
            return parseResponse(response.body());

        

        } catch (HttpConnectTimeoutException e) {

            throw new IllegalStateException(
                    "Connection to llama-server timed out.", e
            );

        } catch (HttpTimeoutException e) {

            throw new IllegalStateException(
                    "llama-server response timed out.", e
            );

        } catch (ConnectException e) {

            throw new IllegalStateException(
                    "Cannot connect to llama-server at " + endpoint, e
            );

        } catch (IOException e) {

            throw new IllegalStateException(
                    "Communication error with llama-server.", e
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Request interrupted.", e
            );
        }
    }
    
    
    
      /**
       * Encodes each message as a separate role and content pair.
       *
       * @param messages conversation in prompt order
       * @return JSON array in the same order
       */
      private JsonNode buildChatMessages(List<Message> messages) {

      var chatMessages = mapper.createArrayNode();

      for (Message message : messages) {

          chatMessages.addObject()
                  .put("role", message.role())
                  .put("content", message.content());
      }

      return chatMessages;
     }


    /**
     * Builds a non-streaming chat request with temperature set to zero.
     * The optional schema applies only to structured requests.
     *
     * @param messages instructions and input for the model
     * @param maxTokens upper bound on generated tokens
     * @param format response constraint, or {@code null} to omit {@code response_format}
     * @return serialized JSON request body
     */
    private String buildRequestBody(
            List<Message> messages,
            int maxTokens,          
            Map<String, ?> format   
    ) {

        var body = mapper.createObjectNode();

        body.put("model", "local-qwen");
        body.set("messages", buildChatMessages(messages));
        body.put("max_tokens", maxTokens);
        body.put("temperature", 0.0);
        body.put("stream", false);

        if (format != null) { 
            body.set("response_format", mapper.valueToTree(format));
        }

        return body.toString();
    }
    
    

    /**
     * Defines a strict schema for two priorities, two interests and one
     * conversation angle. {@link LeadProfile} checks the actual text and
     * rejects duplicates within each pair.
     *
     * @return the {@code response_format} object for a profile request
     */
    private static Map<String, ?> profileFormat() {

        var text = Map.of(
                "type", "string"
        );

        var pair = Map.of(
                "type", "array",
                "items", text,
                "minItems", 2,
                "maxItems", 2
        );

        Map<String, Object> fields = new LinkedHashMap<>();

        fields.put("priorities", pair);
        fields.put("interests", pair);
        fields.put("angle", text);

        var schema = Map.of(
                "type", "object",
                "properties", fields,
                "required", List.of(
                        "priorities",
                        "interests",
                        "angle"
                ),
                "additionalProperties", false
        );

        return Map.of(
                "type", "json_schema",
                "json_schema", Map.of(
                        "name", "lead_profile",
                        "strict", true,
                        "schema", schema
                )
        );
    }   

    /**
     * Reads the first chat choice only when its finish reason is {@code stop}.
     * A reply marked {@code length} is discarded even if it ends in a period.
     *
     * @param json response body from the chat endpoint
     * @return nonblank assistant text with surrounding whitespace removed
     * @throws IllegalStateException if the JSON is invalid, the first choice is
     *         missing or incomplete, or its content is empty or non-textual
     */
    private String parseResponse(String json) {
    try {
        JsonNode root = mapper.readTree(json);

        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            throw new IllegalStateException("Missing or empty 'choices' in LLaMA response");
        }

        JsonNode choice = choices.get(0);

        String finishReason = choice.path("finish_reason").asText(""); 

        if ("length".equals(finishReason)) {
            throw new IllegalStateException(
                    "Token limit reached. Partial response discarded."
            );
        }

        if (!"stop".equals(finishReason)) {
            throw new IllegalStateException(
                    "Missing or unexpected finish_reason."
            );
        }

	JsonNode content = choice.path("message").path("content");

        if (!content.isTextual() || content.asText().isBlank()) {
            throw new IllegalStateException("Missing, invalid or empty chat response.");
        }

	return content.asText().strip();

    } catch (IOException e) {
        throw new IllegalStateException("Invalid chat response.", e);
      }
   }

}
