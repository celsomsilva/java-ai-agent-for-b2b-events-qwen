package com.celso.agentdemo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentDemoTest {

    @TempDir
    Path directory;

    private final DatabaseManager db = new DatabaseManager() {

        @Override
        public Connection getConnection() throws SQLException {

            return DriverManager.getConnection(
                    "jdbc:sqlite:" + directory.resolve("test.db")
            );
        }
    };

    private final Lead emily = new Lead(
            "Emily Carter",
            "CTO",
            "Example Healthcare",
            800
    );

    private final Event event = new Event(
            "Web Summit",
            LocalDate.of(2027, 1, 21),
            "Lisbon, Portugal"
    );

    private final String sentence =
            "We could explore how Example Healthcare can protect patient records.";

    private class Stub extends LLM {

        @Override
        LeadProfile generateProfile(List<Message> messages) {

	assertFalse(messages.get(1).content().contains(event.getName()));

	assertTrue(messages.get(1).content().contains("Company:"));

            return new LeadProfile(
                    List.of("Protect data", "Maintain care"),
                    List.of("Access controls", "Backup testing"),
                    "How can care continue?"
            );
        }

        @Override
        public String generateResponse(List<Message> messages) {

            String prompt = messages.get(1).content();

            assertTrue(prompt.contains(event.getName()));
            assertTrue(prompt.contains("January 21, 2027"));
            assertTrue(prompt.contains("Lisbon, Portugal"));
            assertTrue(prompt.contains("Access controls"));

            return sentence + " Extra sentence.";
        }
    }

    private String run(Lead lead, LLM llm) {

        var buffer = new ByteArrayOutputStream();

        try (var out = new PrintStream(
                buffer, true, StandardCharsets.UTF_8)) {

            AgentDemo.run(db, llm, event, lead, out);
        }

        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    void separatesLeadsAndSavesTheDisplayedInvitation()
            throws SQLException {

        Lead grace = new Lead(
                "Grace Miller",
                "CTO",
                "Example Healthcare",
                800
        );

        var reports = List.of(
                run(emily, new Stub()),
                run(grace, new Stub())
        );

        assertFalse(reports.get(1).contains("Lead #1"));
        assertFalse(reports.get(1).contains("Hi Emily,"));

        String sql = """
                SELECT id, status,
                  (SELECT count(*) FROM interaction
                   WHERE lead_id = lead.id) AS contacts,

                  (SELECT count(*) FROM meeting
                   WHERE lead_id = lead.id) AS meetings,

                  (SELECT scheduled_at FROM meeting
                   WHERE lead_id = lead.id) AS scheduled,

                  (SELECT message FROM interaction
                   WHERE lead_id = lead.id
                   AND type = 'INVITATION') AS body

                FROM lead ORDER BY id
                """;

        try (var conn = db.getConnection();
             var stmt = conn.createStatement();
             var rows = stmt.executeQuery(sql)) {

            for (int i = 0; i < 2; i++) {

                assertTrue(rows.next());

                assertEquals(i + 1, rows.getInt("id"));
                assertEquals(6, rows.getInt("contacts"));
                assertEquals(1, rows.getInt("meetings"));

                assertEquals(
                        "MEETING_SCHEDULED",
                        rows.getString("status")
                );

                assertEquals(
                        "2027-02-01T10:00",
                        rows.getString("scheduled")
                );

                String body = rows.getString("body");

                assertTrue(
                        body.startsWith(
                                i == 0 ? "Hi Emily," : "Hi Grace,"
                        )
                );

                assertTrue(
                        body.contains("Lisbon, Portugal on January 21, 2027.")
                );

                assertTrue(body.contains(sentence));

                assertTrue(
                        body.endsWith("Can I reserve a seat for you?")
                );

                String report = reports.get(i);

                assertTrue(report.contains("Lead #" + (i + 1)));
                assertTrue(report.contains("HOT  |  60 points"));

                assertFalse(report.contains("Extra sentence"));

                assertTrue(
                        report.lines().allMatch(
                                line -> line.length() <= 76
                        )
                );

                assertTrue(
                        report.replaceAll("\\s+", " ")
                                .contains(
                                        body.replaceAll("\\s+", " ")
                                )
                );
            }

            assertFalse(rows.next());
        }
    }

    @Test
    void datesAllSixContactsRelativeToTheEvent()
            throws SQLException {

        run(emily, new Stub());

        try (var conn = db.getConnection();
             var stmt = conn.createStatement();
             var rows = stmt.executeQuery(
                     "SELECT created_at FROM interaction ORDER BY id")) {

            for (int offset : new int[]{-30, -7, -1, 1, 3, 7}) {

                assertTrue(rows.next());

                var expected = event.getDate()
                        .plusDays(offset)
                        .atTime(9, 0);

                assertEquals(
                        expected.toString(),
                        rows.getString(1)
                );
            }

            assertFalse(rows.next());
        }
    }

    @Test
    void skipsSecondRequestWhenProfileFails()
            throws SQLException {

        String report = run(emily, new Stub() {

            @Override
            LeadProfile generateProfile(List<Message> messages) {
                throw new IllegalStateException(
                        "Token limit reached."
                );
            }

            @Override
            public String generateResponse(List<Message> messages) {
                return fail("Unexpected second request");
            }
        });

        assertTrue(report.contains("Token limit reached."));
        assertTrue(report.contains("Basic invitation (template)"));
        assertFalse(report.contains("Suggested talking points"));

        String sql =
                "SELECT message FROM interaction WHERE type = 'INVITATION'";

        try (var conn = db.getConnection();
             var stmt = conn.createStatement();
             var rows = stmt.executeQuery(sql)) {

            assertTrue(rows.next());

            assertFalse(rows.getString(1).contains("Token limit"));

            assertTrue(
                    rows.getString(1)
                            .contains("Lisbon, Portugal on January 21, 2027.")
            );
        }
    }

    @Test
    void keepsProfileWhenInvitationIsInvalid() {

        String report = run(emily, new Stub() {

            @Override
            public String generateResponse(List<Message> messages) {

                return PromptBuilder.opening(emily)
                        + "use [placeholder].";
            }
        });

        assertTrue(report.contains("Suggested talking points"));
        assertTrue(report.contains("Basic invitation (template)"));
        assertFalse(report.contains("placeholder"));
    }

    /** Verifies that a rejected status change also rolls back the meeting. */
    @Test
    void rollsBackMeetingWhenStatusUpdateFails() throws SQLException {
        db.initializeDatabase();

        try (var conn = db.getConnection();
             var stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TRIGGER reject_meeting_status
                    BEFORE UPDATE OF status ON lead
                    WHEN NEW.status = 'MEETING_SCHEDULED'
                    BEGIN
                        SELECT RAISE(ABORT, 'forced status failure');
                    END
                    """);

            var error = assertThrows(IllegalStateException.class,
                    () -> run(emily, new Stub()));
            var cause = assertInstanceOf(SQLException.class, error.getCause());
            assertTrue(cause.getMessage().contains("forced status failure"));

            try (var rows = stmt.executeQuery("""
                    SELECT status, (SELECT COUNT(*) FROM meeting) AS meetings
                    FROM lead
                    """)) {
                assertTrue(rows.next());
                assertEquals("QUALIFIED", rows.getString("status"));
                assertEquals(0, rows.getInt("meetings"));
                assertFalse(rows.next());
            }
        }
    }

    @Test
    void validatesDiscussionSentence() {

        assertThrows(
                IllegalStateException.class,
                () -> AgentDemo.discussionSentence(
                        emily,
                        PromptBuilder.opening(emily) + "protect"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> AgentDemo.discussionSentence(
                        emily,
                        "We could explore how Other Corp can help."
                )
        );

        assertEquals(
                sentence,
                AgentDemo.discussionSentence(
                        emily,
                        "\"" + sentence + "\""
                )
        );
    }

    @Test
    void scoresWholeWords() {

        var director = new Lead(
                "Grace", "IT Director", "Example", 800
        );

        var contractor = new Lead(
                "Alex", "Contractor", "Example", 50
        );

        assertEquals(
                LeadQualification.HOT,
                AgentDemo.score(emily).qualification()
        );

        assertEquals(
                LeadQualification.WARM,
                AgentDemo.score(director).qualification()
        );

        assertEquals(
                LeadQualification.COLD,
                AgentDemo.score(contractor).qualification()
        );
    }
}
