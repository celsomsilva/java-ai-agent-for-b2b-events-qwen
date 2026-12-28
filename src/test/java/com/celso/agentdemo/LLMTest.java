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

class LLMTest {

    private final MockWebServer server = new MockWebServer();

    private final ObjectMapper mapper = new ObjectMapper();

    private final List<Message> messages = List.of(
            new Message("system", "Use English."),
            new Message(
                    "user",
                    "Lisbon, Portugal\nA \"quote\" and a backslash \\"
            )
    );

    private LLM llm;

    @BeforeEach
    void start() throws IOException {

        server.start();

        llm = new LLM(server.url("/").uri());
    }

    @AfterEach
    void close() throws IOException {

        server.shutdown();
    }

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
