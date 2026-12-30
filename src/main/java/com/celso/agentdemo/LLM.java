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

public class LLM {

/**
 * Generates a response from a Large Language Model based on a list of messages.
 *
 * This method acts as an abstraction layer between the application and the
 * underlying LLM provider. By isolating all HTTP, JSON, and prompt-handling
 * logic in a single place, the rest of the codebase remains independent from
 * any specific vendor or API format.
 *
 * The current implementation targets a local LLaMA-compatible endpoint
 * and performs a single request-response interaction per invocation.
 *
 * Benefits of this approach:
 * - Provider flexibility: the backend model or API can be replaced with minimal impact.
 * - API stability: changes in external LLM APIs are contained within this class.
 * - Testability: responses can be mocked without relying on third-party SDKs.
 * - Observability and control: logging, error handling, and execution limits are centralized.
 *
 * While the current implementation uses a locally hosted LLaMA server,
 * the design allows alternative providers or adapters to be introduced.
 *
 * @param messages list of user/system messages used to build the prompt
 * @return generated model response as plain text
 *
 * The message model used by this class is immutable,
 * ensuring safe prompt construction and predictable behavior.
 */


	
	
    /**  
     *
     * USING LLAMA INSTEAD OF OPENAI
     *	
     */
	

    private final URI endpoint;

    public LLM() {
        this(URI.create("http://localhost:8080"));
    }

    LLM(URI server) {
        this.endpoint = server.resolve("/v1/chat/completions");
    }


    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
            
    private final ObjectMapper mapper = new ObjectMapper();
    
    

    /*
     * Public API (equivalent to the OpenAI SDK)
     */
     
	public String generateResponse(List<Message> messages) {

	    return chat(messages, 96, null);
	}
	
	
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
    
    
    
      private JsonNode buildChatMessages(List<Message> messages) {

      var chatMessages = mapper.createArrayNode();

      for (Message message : messages) {

          chatMessages.addObject()
                  .put("role", message.role())
                  .put("content", message.content());
      }

      return chatMessages;
     }


    /*
     * Builds the Chat Completions request body.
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

    /*
     *  Response parsing (REPLACES the OpenAI SDK)	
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
