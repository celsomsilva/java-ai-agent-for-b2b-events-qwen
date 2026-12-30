package com.celso.agentdemo;

import java.util.List;
import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Simulates one lead's path from an event invitation to a sales meeting.
 *
 * <p>Java scores the lead and sets the dates. A local model suggests talking
 * points and one sentence for the invitation. If either request fails, the
 * simulation continues with a template and records the same six contacts.
 *
 * <p>Run with {@code --history} to print the leads, interactions and meetings
 * already stored in SQLite.
 */
public class AgentDemo {

    /** Role points for a CTO or CISO. */
    private static final int EXECUTIVE_SCORE = 40;
    /** Role points for a director or manager. */
    private static final int MANAGER_SCORE = 25;
    /** Role points for all other job titles. */
    private static final int DEFAULT_ROLE_SCORE = 10;

    /** Points for companies with at least 1,000 employees. */
    private static final int LARGE_COMPANY_SCORE = 25;
    /** Points for companies with 200 to 999 employees. */
    private static final int MEDIUM_COMPANY_SCORE = 20;
    /** Points for companies with fewer than 200 employees. */
    private static final int SMALL_COMPANY_SCORE = 5;

    /** Minimum total for a hot lead. */
    private static final int HOT_THRESHOLD = 60;
    /** Minimum total for a warm lead. */
    private static final int WARM_THRESHOLD = 35;
    
    
    
    /**
     * Runs the event simulation or prints the stored history.
     * With {@code --history}, the program skips lead creation and model requests.
     *
     * @param args command-line arguments, optionally including {@code --history}
     * @throws RuntimeException if the database cannot be initialized, read or updated
     */
    public static void main(String[] args) {

	    DatabaseManager db = new DatabaseManager();

	    if (List.of(args).contains("--history")) {

		db.initializeDatabase();

		db.printAllLeads();
		db.printAllInteractions();
		db.printAllMeetings();

		return;
	    }

	    Event event = new Event(
		    "Web Summit",
		    LocalDate.now().plusDays(30),
		    "Lisbon, Portugal"
	    );

	    Lead lead = new Lead(
		    "Emily Carter",
		    "CTO",
		    "Example Healthcare",
		    800
	    );

	    run(db, new LLM(), event, lead, System.out);
	}

	/**
	 * Scores one lead, records six contacts and schedules a meeting at 10:00.
	 * The meeting falls ten days after the event, moving to Monday if necessary.
	 * The meeting and the new lead status share a transaction. Earlier writes
	 * remain in the database if scheduling fails.
	 *
	 * @param db storage for the lead, contacts and meeting
	 * @param llm client for the profile and invitation requests
	 * @param event reference date for the simulation
	 * @param lead person to qualify and invite
	 * @param out destination for this lead's report
	 * @throws RuntimeException if a database operation fails
	 */
	static void run(
		DatabaseManager db,
		LLM llm,
		Event event,
		Lead lead,
		java.io.PrintStream out
	) {

	    db.initializeDatabase();

	    Score score = score(lead);

	    LeadQualification qualification =
		    score.qualification();

	    long leadId = db.saveLead(
		    lead,
		    qualification,
		    LeadStatus.QUALIFIED
	    );

	    ConsoleReport.header(out, event, lead, score);

	    Personalization result =
		    personalize(llm, event, lead);

	    String message =
		    invite(event, lead, result.sentence());

	    List<Interaction> before =
		    new PreEventWorkflow()
		            .execute(db, leadId, event, message);

	    List<Interaction> after =
		    new PostEventWorkflow()
		            .execute(db, leadId, event);

	    LocalDate meetingDay =
		    event.getDate().plusDays(10);

	    while (meetingDay.getDayOfWeek() == DayOfWeek.SATURDAY
		    || meetingDay.getDayOfWeek() == DayOfWeek.SUNDAY) {

		meetingDay = meetingDay.plusDays(1);
	    }

	    Meeting meeting = new Meeting(
		    leadId,
		    meetingDay.atTime(10, 0),
		    "SCHEDULED"
	    );

	    db.scheduleMeeting(meeting);

	    ConsoleReport.details(
		    out,
		    event,
		    qualification,
		    result,
		    before,
		    after,
		    meeting
	    );
	}
	
	/**
	 * Keeps the two parts of the qualification score separate for reporting.
	 *
	 * @param role points awarded for the job title
	 * @param company points awarded for the number of employees
	 */
	record Score(int role, int company) {

	    /**
	     * Adds the role and company size scores.
	     *
	     * @return total qualification points
	     */
	    int total() {
		return role + company;
	    }
	    

	    /**
	     * Classifies the lead by total score. A lead with at least
	     * {@value AgentDemo#HOT_THRESHOLD} points is {@code HOT}. Among the remaining
	     * leads, those with at least {@value AgentDemo#WARM_THRESHOLD} points are
	     * {@code WARM}. All others are {@code COLD}.
	     *
	     * @return the qualification for this score
	     */
	    LeadQualification qualification() {

		if (total() >= HOT_THRESHOLD) {
		    return LeadQualification.HOT;
		}

		if (total() >= WARM_THRESHOLD) {
		    return LeadQualification.WARM;
		}

		return LeadQualification.COLD;
	    }
	}
	
	/**
	 * Scores a lead by job title and employee count.
	 * Titles are matched as whole words, so the letters "cto" in "director"
	 * do not count as an executive title.
	 *
	 * @param lead lead to evaluate
	 * @return separate scores for the job title and company size
	 */
	static Score score(Lead lead) {

	    List<String> words = List.of(
		    lead.getRole()
		            .toLowerCase(java.util.Locale.ROOT)
		            .split("\\W+")
	    );

	    int role = DEFAULT_ROLE_SCORE;

	    if (words.contains("cto")
		    || words.contains("ciso")) {

		role = EXECUTIVE_SCORE;

	    } else if (words.contains("director")
		    || words.contains("manager")) {

		role = MANAGER_SCORE;
	    }

	    int company = SMALL_COMPANY_SCORE;

	    if (lead.getCompanySize() >= 1000) {

		company = LARGE_COMPANY_SCORE;

	    } else if (lead.getCompanySize() >= 200) {

		company = MEDIUM_COMPANY_SCORE;
	    }

	    return new Score(role, company);
	}

    
	/**
	 * Keeps a valid profile even if the invitation request fails.
	 *
	 * @param profile suggested topics, or {@code null} if the profile request failed
	 * @param sentence validated sentence, or an empty string for the template
	 * @param warning diagnostic for the report, or {@code null} on success
	 */
	record Personalization(
		LeadProfile profile,
		String sentence,
		String warning
	) {}
	
	
	
	/**
	 * Requests a profile, then uses its first interest to draft one sentence.
	 * If the profile is unavailable, the second request is skipped.
	 * Diagnostics appear only in the report.
	 *
	 * @param llm client used for both requests
	 * @param event event details for the invitation prompt only
	 * @param lead recipient of the invitation
	 * @return available profile, invitation sentence and any diagnostic
	 */
	private static Personalization personalize(
		LLM llm,
		Event event,
		Lead lead
	) {

	    LeadProfile profile = null;

	    try {
		profile = llm.generateProfile(
			PromptBuilder.profile(lead)
		);

		String reply = llm.generateResponse(
		        PromptBuilder.invitation(lead, event, profile)
		);

		String sentence = discussionSentence(lead, reply);

		return new Personalization(
		        profile, sentence, null
		);

	    } catch (IllegalStateException e) {

		return new Personalization(
		        profile, "", e.getMessage()
		);
	    }
	}
	

	/**
	 * Extracts the first sentence beginning with {@link PromptBuilder#opening(Lead)}.
	 * The completion must contain 5 to 180 characters before the final period.
	 * It cannot contain any other periods, question marks, exclamation marks,
	 * line breaks or square, curly or angle brackets.
	 *
	 * @param lead lead whose company must appear in the opening
	 * @param reply model response to the invitation prompt
	 * @return the accepted sentence, including its final period
	 * @throws IllegalStateException if the opening or the completion is invalid
	 */
	static String discussionSentence(
		Lead lead,
		String reply
	) {

	    String opening = PromptBuilder.opening(lead);

	    String text = reply
		    .replaceFirst("^[\"“]", "")
		    .replaceFirst("[\"”]$", "");

	    if (text.startsWith(opening)) {

		String idea = text.substring(opening.length())
		        .split("(?<=\\.)\\s+", 2)[0];

		if (idea.matches("[^.!?\\[\\]{}<>\\r\\n]{5,180}\\.")) {
		    return opening + idea;
		}
	    }

	    throw new IllegalStateException(
		    "Expected a complete discussion sentence."
	    );
	}
	
	
	/**
	 * Builds an invitation from the recipient's first name and the event details.
	 * An empty discussion sentence selects the basic invitation.
	 *
	 * @param event source of the event name, location and date
	 * @param lead recipient of the invitation
	 * @param sentence validated discussion sentence, or an empty string
	 * @return complete invitation ready to display and store
	 */
	private static String invite(
		Event event,
		Lead lead,
		String sentence
	) {

	    String firstName = lead.getName()
		    .strip()
		    .split("\\s+")[0];

	    String opening =
		    "I'd like to invite you to the %s in %s on %s."
		            .formatted(
		                    event.getName(),
		                    event.getLocation(),
		                    PromptBuilder.eventDate(event)
		            );

	    String body = sentence.isEmpty()
		    ? opening
		    : opening + " " + sentence;

	    return "Hi " + firstName + ",\n\n"
		    + body
		    + "\n\nCan I reserve a seat for you?";
	}
	       
}
