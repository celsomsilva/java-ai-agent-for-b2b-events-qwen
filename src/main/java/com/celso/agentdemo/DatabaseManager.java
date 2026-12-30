package com.celso.agentdemo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;


/**
 * DatabaseManager
 *
 * Centralizes database access and schema
 * initialization for the application.
 *
 * The current implementation uses SQLite
 * to provide lightweight persistence with
 * minimal deployment requirements.
 */
public class DatabaseManager {

    private static final String DATABASE_URL =
            "jdbc:sqlite:agent.db";
            
            
    /**
     * Creates and returns a new database connection.
     *
     * @return active SQLite connection
     * @throws SQLException if the connection
     * cannot be established
     */
    public Connection getConnection()
            throws SQLException {

        return DriverManager.getConnection(
                DATABASE_URL
        );
    }
    
    
    
   /**
   * Initializes the application database schema.
   *
   * All required tables are created if they
   * do not already exist.
   */ 
   public void initializeDatabase() {

        createLeadTable();

        createInteractionTable();
        
        createMeetingTable();
   }


   /**
    * Creates the lead table used to store
    * captured lead information together with
    * qualification and workflow status.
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
     * Creates the interaction table used to store
     * communication history and workflow events.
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
  	 * Creates the meeting table used to store
  	 * scheduled commercial meetings.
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
	 * Persists a lead into the database.
	 *
	 * The lead qualification and workflow status
	 * are stored together with the lead profile,
	 * allowing the application to track both
	 * commercial value and funnel progression.
	 *
	 * @param lead lead to persist
	 * @param qualification lead qualification level
	 * @param status current workflow status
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
     * Updates the status of an existing lead.
     *
     * @param leadId ID returned by saveLead
     * @param status new lead status
     */
    public void updateLeadStatus(long leadId, LeadStatus status) {
        try (Connection conn = getConnection()) {
            updateLeadStatus(conn, leadId, status);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update lead status", e);
        }
    }

    /** Updates exactly one lead using the caller's connection. */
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
	 * Prints all leads currently stored in the database.
	 *
	 * This method is intended for demonstration,
	 * validation, and debugging purposes.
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
	 * Prints all interactions currently stored
	 * in the database.
	 *
	 * This method is intended for demonstration,
	 * validation, and debugging purposes.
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
 	* Prints all meetings currently stored
 	* in the database.
 	*
 	* This method is intended for demonstration,
 	* validation, and debugging purposes.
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
 	* Persists an interaction into the database.
 	*
 	* @param interaction interaction to persist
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
     * Saves a meeting without changing the lead status.
     *
     * @param meeting meeting to persist
     */
    public void saveMeeting(Meeting meeting) {
        try (Connection conn = getConnection()) {
            saveMeeting(conn, meeting);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save meeting", e);
        }
    }

    /** Inserts one meeting using the caller's connection. */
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
     * Saves a scheduled meeting and updates its lead in one transaction.
     * If either write fails, both changes are rolled back.
     *
     * @param meeting meeting with status SCHEDULED
     * @throws IllegalArgumentException if the meeting is not scheduled
     * @throws IllegalStateException if the database operation fails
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
	 * Removes all application data and resets SQLite auto-increment counters.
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
