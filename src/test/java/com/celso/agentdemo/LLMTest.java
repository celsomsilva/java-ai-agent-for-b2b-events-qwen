package com.celso.agentdemo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the chat client against a local HTTP server with scripted responses. */
class LLMTest {

    /** Local endpoint that records requests and serves queued replies. */
    private final MockWebServer server = new MockWebServer();

    /** JSON codec for the request and response fixtures. */
    private final ObjectMapper mapper = new ObjectMapper();

    /** Two roles and text containing a newline, quotes and a backslash. */
    private final List<Message> messages = List.of(
            new Message("system", "Use English."),
            new Message(
                    "user",
                    "Lisbon, Portugal\nA \"quote\" and a backslash \\"
            )
    );

    /** Client connected to the test server. */
    private LLM llm;

    /**
     * Starts the mock server and points the client at its assigned port.
     *
     * @throws IOException if the server cannot start
     */
    @BeforeEach
    void start() throws IOException {

        server.start();

        llm = new LLM(server.url("/").uri());
    }

    /**
     * Stops the mock server after each test.
     *
     * @throws IOException if shutdown fails
     */
    @AfterEach
    void close() throws IOException {

        server.shutdown();
    }

    /**
     * Queues a response containing one assistant choice.
     *
     * @param reason finish reason to report for the choice
     * @param content assistant text to embed in the response
     * @throws IOException if the fixture cannot be serialized
     */
    private void reply(
            String reason,
            String content
    ) throws IOException {

        var choice = Map.of(
                "finish_reason", reason,
                "message", Map.of("content", content)
        );

        var body = Map.of("choices", List.of(choice));

        server.enqueue(
                new MockResponse()
                        .setBody(mapper.writeValueAsString(body))
        );
    }

    /**
     * Waits up to two seconds for a request and checks the HTTP method and path.
     *
     * @return the recorded request body as a JSON tree
     * @throws Exception if waiting is interrupted or the JSON cannot be parsed
     */
    private JsonNode request() throws Exception {

        var req = server.takeRequest(2, TimeUnit.SECONDS);

        assertNotNull(req);

        assertEquals("POST", req.getMethod());

        assertEquals(
                "/v1/chat/completions",
                req.getPath()
        );

        return mapper.readTree(req.getBody().readUtf8());
    }

    /**
     * Checks that both roles and the user's special characters survive serialization
     * and that a plain-text request omits the response schema.
     *
     * @throws Exception if the mock exchange cannot be prepared or inspected
     */
    @Test
    void sendsRolesAndEscapesContent() throws Exception {

        reply("stop", "  Complete answer.  ");

        assertEquals(
                "Complete answer.",
                llm.generateResponse(messages)
        );

        JsonNode body = request();

        assertFalse(body.has("prompt"));
        assertFalse(body.has("stop"));
        assertFalse(body.has("response_format"));

        assertEquals(
                96,
                body.path("max_tokens").asInt()
        );

        assertEquals(
                "system",
                body.at("/messages/0/role").asText()
        );

        assertEquals(
                "user",
                body.at("/messages/1/role").asText()
        );

        assertEquals(
                messages.get(1).content(),
                body.at("/messages/1/content").asText()
        );
    }

    /**
     * Checks the profile token limit, both two-item array constraints and the
     * decoded interests.
     *
     * @throws Exception if the mock exchange cannot be prepared or inspected
     */
    @Test
    void requestsStructuredProfile() throws Exception {

        reply("stop", """
                {
                    "priorities":["Maintain care","Protect data"],
                    "interests":["Access control","Backup testing"],
                    "angle":"How can care continue?"
                }
                """);

        LeadProfile profile = llm.generateProfile(messages);

        assertEquals(
                "Backup testing",
                profile.interests().get(1)
        );

        JsonNode body = request();

        assertEquals(
                192,
                body.path("max_tokens").asInt()
        );

        assertEquals(
                "json_schema",
                body.at("/response_format/type").asText()
        );

        var fields = body.at(
                "/response_format/json_schema/schema/properties"
        );

        for (String field : List.of("interests", "priorities")) {

            assertEquals(
                    2,
                    fields.path(field).path("minItems").asInt()
            );

            assertEquals(
                    2,
                    fields.path(field).path("maxItems").asInt()
            );
        }
    }

    /**
     * Checks that a length limit takes precedence over a final period.
     *
     * @throws Exception if the truncated response cannot be prepared
     */
    @Test
    void rejectsTruncationEvenWithFinalPeriod()
            throws Exception {

        reply("length", "This looks complete.");

        var error = assertThrows(
                IllegalStateException.class,
                () -> llm.generateResponse(messages)
        );

        assertTrue(error.getMessage().contains("Token limit"));
    }

    /**
     * Checks that an invalid profile fails even when the server reports a normal stop.
     *
     * @param content malformed, incomplete or duplicate profile data
     * @throws Exception if the mock response cannot be prepared
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "Not JSON",
            "{}",
            "null",
            "{\"priorities\":[\"A\",\"A\"],\"interests\":[\"B\",\"C\"],\"angle\":\"D?\"}",
            "{\"priorities\":[\"A\",\"B\"],\"interests\":[\"C\"],\"angle\":\"D?\"}"
    })
    void rejectsInvalidProfiles(String content)
            throws Exception {

        reply("stop", content);

        assertThrows(
                IllegalStateException.class,
                () -> llm.generateProfile(messages)
        );
    }

    /**
     * Checks that the client rejects malformed replies and incomplete choices.
     *
     * @param body raw HTTP response body to feed the client
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "not JSON",
            "{\"choices\":[]}",
            "{\"choices\":[{\"message\":{\"content\":\"No reason\"}}]}",
            "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"  \"}}]}"
    })
    void rejectsInvalidResponses(String body) {

        server.enqueue(
                new MockResponse().setBody(body)
        );

        assertThrows(
                IllegalStateException.class,
                () -> llm.generateResponse(messages)
        );
    }

    /** Checks that a server error preserves the HTTP status in the diagnostic. */
    @Test
    void reportsHttpError() {

        server.enqueue(
                new MockResponse()
                        .setResponseCode(503)
                        .setBody("Server starting")
        );

        var error = assertThrows(
                IllegalStateException.class,
                () -> llm.generateResponse(messages)
        );

        assertTrue(error.getMessage().contains("503"));
    }
}
