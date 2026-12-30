package com.celso.agentdemo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MessageTest
 *
 * Unit tests for the Message class.
 */
class MessageTest {

    /** Checks that a user message retains both its role and its text. */
    @Test
    void shouldCreateValidMessage() {

        Message message =
                new Message(
                        "user",
                        "Hello"
                );

        assertEquals(
                "user",
                message.role()
        );

        assertEquals(
                "Hello",
                message.content()
        );
    }

    /** Checks that a missing role produces an error identifying the role field. */
    @Test
    void shouldRejectNullRole() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new Message(
                                null,
                                "Hello"
                        )
                );

        assertTrue(
                exception.getMessage()
                        .contains("role")
        );
    }

    /** Checks that a whitespace-only role produces a role-specific error. */
    @Test
    void shouldRejectBlankRole() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new Message(
                                " ",
                                "Hello"
                        )
                );

        assertTrue(
                exception.getMessage()
                        .contains("role")
        );
    }

    /** Checks that missing text produces an error identifying the content field. */
    @Test
    void shouldRejectNullContent() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new Message(
                                "user",
                                null
                        )
                );

        assertTrue(
                exception.getMessage()
                        .contains("content")
        );
    }

    /** Checks that whitespace-only text produces a content-specific error. */
    @Test
    void shouldRejectBlankContent() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new Message(
                                "user",
                                " "
                        )
                );

        assertTrue(
                exception.getMessage()
                        .contains("content")
        );
    }

    /** Checks that trimming both fields preserves spaces inside the message. */
    @Test
    void shouldTrimRoleAndContent() {

        Message message =
                new Message(
                        " user ",
                        " hello world "
                );

        assertEquals(
                "user",
                message.role()
        );

        assertEquals(
                "hello world",
                message.content()
        );
    }
}
