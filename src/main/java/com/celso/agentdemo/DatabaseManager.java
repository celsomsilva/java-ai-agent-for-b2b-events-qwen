package com.celso.agentdemo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;


/**
 * Stores leads, contacts and meetings in SQLite.
 * Use {@link #scheduleMeeting(Meeting)} when the meeting and lead status
 * must be committed together.
 */
public class DatabaseManager {

    /** SQLite file relative to the application working directory. */
    private static final String DATABASE_URL =
            "jdbc:sqlite:agent.db";
            
            
    /**
     * Opens a new SQLite connection. The caller is responsible for closing it.
     *
     * @return an open connection to the application database
     * @throws SQLException if the connection cannot be established
     */
    public Connection getConnection()
            throws SQLException {

        return DriverManager.getConnection(
                DATABASE_URL
        );
    }
    
    
    
   /**
    * Creates any missing lead, interaction and meeting tables.
    * Existing rows are preserved.
    *
    * @throws RuntimeException if a table cannot be created
    */
   public void initializeDatabase() {

        createLeadTable();

        createInteractionTable();
        
        createMeetingTable();
   }


    /**
     * Creates the table for lead details, qualification and workflow status if absent.
     *
     * @throws RuntimeException if SQLite cannot create the table
     */
    private void createLeadTable() {

        String sql = """
            CREATE TABLE IF NOT EXISTS lead (

                id INTEGER PRIMARY KEY AUTOINCREMENT,

                name TEXT NOT NULL,

                role TEXT NOT NULL,

                company TEXT NOT NULL,

                company_size INTEGER NOT NULL,

                qualification TEXT NOT NULL,

                status TEXT NOT NULL
            )
            """;

        try (
                Connection conn = getConnection();
                Statement stmt = conn.createStatement()
        ) {

            stmt.execute(sql);

        } catch (SQLException e) {

            throw new RuntimeException(
                    "Failed to create lead table",
                    e
            );
        }
    }
    
    
    /**
     * Creates the table for message text and simulated contact times if absent.
     *
     * @throws RuntimeException if SQLite cannot create the table
     */
    private void createInteractionTable() {

	    String sql = """
		CREATE TABLE IF NOT EXISTS interaction (

		    id INTEGER PRIMARY KEY AUTOINCREMENT,

		    lead_id INTEGER NOT NULL,

		    type TEXT NOT NULL,

		    message TEXT NOT NULL,

		    created_at TEXT NOT NULL
		)
		""";

	    try (
		    Connection conn = getConnection();
		    Statement stmt = conn.createStatement()
	    ) {

		stmt.execute(sql);

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to create interaction table",
		        e
		);
	    }
  }
  
	/**
	 * Creates the table for meeting times and statuses if absent.
	 *
	 * @throws RuntimeException if SQLite cannot create the table
	 */
	private void createMeetingTable() {

	    String sql = """
		CREATE TABLE IF NOT EXISTS meeting (

		    id INTEGER PRIMARY KEY AUTOINCREMENT,

		    lead_id INTEGER NOT NULL,

		    scheduled_at TEXT NOT NULL,

		    status TEXT NOT NULL
		)
		""";

	    try (
		    Connection conn = getConnection();
		    Statement stmt =
		            conn.createStatement()
	    ) {

		stmt.execute(sql);

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to create meeting table",
		        e
		);
	    }
	}  
    
    
	/**
	 * Inserts a new lead and reads the ID assigned by SQLite.
	 * Subsequent interactions and meetings use this ID.
	 *
	 * @param lead contact and employer details
	 * @param qualification result of scoring the lead
	 * @param status initial workflow status
	 * @return generated ID of the new lead
	 * @throws RuntimeException if the insert fails or SQLite returns no ID
	 */
	public long saveLead(
		Lead lead,
		LeadQualification qualification,
		LeadStatus status
	) {

	    String sql = """
		INSERT INTO lead (

		    name,
		    role,
		    company,
		    company_size,
		    qualification,
		    status

		) VALUES (?, ?, ?, ?, ?, ?)
		""";

	    try (
		    Connection conn = getConnection();
		    PreparedStatement stmt =
		            conn.prepareStatement(sql,
		            Statement.RETURN_GENERATED_KEYS)
	    ) {

		stmt.setString(
		        1,
		        lead.getName()
		);

		stmt.setString(
		        2,
		        lead.getRole()
		);

		stmt.setString(
		        3,
		        lead.getCompany()
		);

		stmt.setInt(
		        4,
		        lead.getCompanySize()
		);

		stmt.setString(
		        5,
		        qualification.name()
		);

		stmt.setString(
		        6,
		        status.name()
		);

                stmt.executeUpdate();

                try (ResultSet keys = stmt.getGeneratedKeys()) {

                    if (!keys.next()) {
                       throw new SQLException(
                               "SQLite did not return a lead ID."
                       );
                   }

                   return keys.getLong(1);
        }

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to save lead",
		        e);
	    }
	}

    /**
     * Updates a single lead using a new connection.
     *
     * @param leadId ID returned by {@link #saveLead}
     * @param status new workflow status
     * @throws IllegalStateException if the ID is unknown or the update fails
     */
    public void updateLeadStatus(long leadId, LeadStatus status) {
        try (Connection conn = getConnection()) {
            updateLeadStatus(conn, leadId, status);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update lead status", e);
        }
    }

    /**
     * Updates exactly one lead on the caller's connection without committing it.
     *
     * @param conn open connection managed by the caller
     * @param leadId ID of the lead to update
     * @param status new workflow status
     * @throws SQLException if the update fails or does not affect exactly one row
     */
    private void updateLeadStatus(Connection conn, long leadId, LeadStatus status)
            throws SQLException {
        String sql = "UPDATE lead SET status = ? WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, leadId);
            if (stmt.executeUpdate() != 1) {
                throw new SQLException("Unknown lead ID " + leadId);
            }
        }
    }

	/**
	 * Prints all leads with their qualifications and workflow statuses
	 * to standard output.
	 *
	 * @throws RuntimeException if the leads cannot be read
	 */
	public void printAllLeads() {

	    String sql =
		    "SELECT * FROM lead";

	    try (
		    Connection conn = getConnection();
		    var stmt = conn.createStatement();
		    ResultSet rs = stmt.executeQuery(sql)
	    ) {

		System.out.println();
		System.out.println(
		        "========== STORED LEADS =========="
		);

		while (rs.next()) {

		    System.out.printf(
		            "%d | %s | %s | %s | %d | %s | %s%n",
		            rs.getInt("id"),
		            rs.getString("name"),
		            rs.getString("role"),
		            rs.getString("company"),
		            rs.getInt("company_size"),
		            rs.getString("qualification"),
		            rs.getString("status")
		    );
		}

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to retrieve leads",
		        e
		);
	    }
	}
	
	/**
	 * Prints all stored contacts with their lead IDs, messages and timestamps
	 * to standard output.
	 *
	 * @throws RuntimeException if the interactions cannot be read
	 */
	public void printAllInteractions() {

	    String sql =
		    "SELECT * FROM interaction";

	    try (
		    Connection conn = getConnection();
		    Statement stmt =
		            conn.createStatement();
		    ResultSet rs =
		            stmt.executeQuery(sql)
	    ) {

		System.out.println();

		System.out.println(
		        "========== STORED INTERACTIONS =========="
		);

		while (rs.next()) {

		    System.out.printf(
		            "%d | %d | %s | %s | %s%n",
		            rs.getInt("id"),
		            rs.getLong("lead_id"),
		            rs.getString("type"),
		            rs.getString("message"),
		            rs.getString("created_at")
		    );
		}

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to retrieve interactions",
		        e
		);
	    }
	}
	
	
	/**
	 * Prints all meetings with their lead IDs, dates and statuses
	 * to standard output.
	 *
	 * @throws RuntimeException if the meetings cannot be read
	 */
	public void printAllMeetings() {

	    String sql =
		    "SELECT * FROM meeting";

	    try (
		    Connection conn = getConnection();
		    Statement stmt =
		            conn.createStatement();
		    ResultSet rs =
		            stmt.executeQuery(sql)
	    ) {

		System.out.println();

		System.out.println(
		        "========== STORED MEETINGS =========="
		);

		while (rs.next()) {

		    System.out.printf(
		            "%d | %d | %s | %s%n",
		            rs.getInt("id"),
		            rs.getLong("lead_id"),
		            rs.getString("scheduled_at"),
		            rs.getString("status")
		    );
		}

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to retrieve meetings",
		        e
		);
	    }
	}
	
	    
	    
	/**
	 * Inserts one contact using its simulated timestamp.
	 *
	 * @param interaction lead ID, contact type, message and scheduled time
	 * @throws RuntimeException if the contact cannot be stored
	 */
	public void saveInteraction(Interaction interaction) {

	    String sql = """
		INSERT INTO interaction (

		    lead_id,
		    type,
		    message,
		    created_at

		) VALUES (?, ?, ?, ?)
		""";

	    try (
		    Connection conn = getConnection();
		    PreparedStatement stmt =
		            conn.prepareStatement(sql)
	    ) {

		stmt.setLong(
		        1,
		        interaction.getLeadId()
		);

		stmt.setString(
		        2,
		        interaction.getType()
		);

		stmt.setString(
		        3,
		        interaction.getMessage()
		);

		stmt.setString(
		        4,
		        interaction.getTimestamp().toString()
		);

		stmt.executeUpdate();

	    } catch (SQLException e) {

		throw new RuntimeException(
		        "Failed to save interaction",
		        e
		);
	    }
	}

    /**
     * Inserts a meeting without changing the lead's status.
     * Use {@link #scheduleMeeting(Meeting)} to update both in one transaction.
     *
     * @param meeting appointment to store
     * @throws IllegalStateException if the insert fails
     */
    public void saveMeeting(Meeting meeting) {
        try (Connection conn = getConnection()) {
            saveMeeting(conn, meeting);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save meeting", e);
        }
    }

    /**
     * Inserts one meeting on the caller's connection, leaving commit and
     * rollback to the caller.
     *
     * @param conn open connection for the insert
     * @param meeting appointment to store
     * @throws SQLException if the insert fails or does not affect exactly one row
     */
    private void saveMeeting(Connection conn, Meeting meeting)
            throws SQLException {
        String sql = """
                INSERT INTO meeting (lead_id, scheduled_at, status)
                VALUES (?, ?, ?)
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, meeting.getLeadId());
            stmt.setString(2, meeting.getDateTime().toString());
            stmt.setString(3, meeting.getStatus());
            if (stmt.executeUpdate() != 1) {
                throw new SQLException("Meeting was not inserted.");
            }
        }
    }

    /**
     * Inserts the meeting and sets the lead status to
     * {@link LeadStatus#MEETING_SCHEDULED} in one transaction.
     * A failed insert or status change triggers a rollback.
     *
     * @param meeting appointment with status {@code SCHEDULED}
     * @throws IllegalArgumentException if the meeting has a different status
     * @throws IllegalStateException if the lead is missing or the database operation fails
     */
    public void scheduleMeeting(Meeting meeting) {
        if (!"SCHEDULED".equals(meeting.getStatus())) {
            throw new IllegalArgumentException("Expected a scheduled meeting.");
        }

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                saveMeeting(conn, meeting);
                updateLeadStatus(conn, meeting.getLeadId(),
                        LeadStatus.MEETING_SCHEDULED);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to schedule meeting", e);
        }
    }

	/**
	 * Deletes all contacts, meetings and leads, then clears SQLite's
	 * auto-increment counters. The deletes run separately. A failure is
	 * reported on standard error and may leave some rows already deleted.
	 */
	public void clearAllData() {

	    try (
		    Connection conn = getConnection();
		    Statement stmt = conn.createStatement()
	    ) {

		stmt.executeUpdate("DELETE FROM interaction");
		stmt.executeUpdate("DELETE FROM meeting");
		stmt.executeUpdate("DELETE FROM lead");

		stmt.executeUpdate("DELETE FROM sqlite_sequence");

		System.out.println(
		        "All application data removed."
		);

	    } catch (SQLException e) {

		System.err.println(
		        "Error clearing database: "
		                + e.getMessage()
		);
	    }
	}	

}
