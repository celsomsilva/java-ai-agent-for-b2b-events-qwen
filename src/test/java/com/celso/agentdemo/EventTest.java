package com.celso.agentdemo;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;



/**
 * EventTest
 *
 * Unit tests for the Event class.
 *
 * These tests verify:
 * - successful object creation
 * - event metadata representation
 * - correct field initialization
 */
 
class EventTest {

    /** Checks that the constructor preserves the event title, date and location. */
    @Test
    void shouldCreateValidEvent() {

        Event event =
                new Event(
                        "Web Summit",
                        LocalDate.of(2026, 7, 2),
                        "Lisbon, Portugal"
                );

        assertEquals(
                "Web Summit",
                event.getName()
        );

        assertEquals(
                LocalDate.of(2026, 7, 2),
                event.getDate()
        );

        assertEquals(
                "Lisbon, Portugal",
                event.getLocation()
        );
    }
}
