package com.celso.agentdemo;

import java.util.List;
import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * AgentDemo
 *
 * Demonstrates an AI-assisted event engagement
 * workflow for lead qualification and conversion.
 *
 * The workflow consists of:
 *
 * 1. Event creation
 * 2. Lead capture
 * 3. Lead qualification
 * 4. SQLite persistence
 * 5. Pre-event engagement workflow
 * 6. Post-event engagement workflow
 * 7. Meeting scheduling
 * 8. Lead enrichment using an LLM
 * 9. Personalized message generation
 * 10. Follow-up recommendation
 *
 * The purpose of this example is educational and
 * illustrates how business rules, workflow
 * automation, persistence, and Large Language
 * Models can be combined inside a Java application.
 */
public class AgentDemo {

    /*
     * Scoring constants.
     *
     * Using named constants avoids magic numbers
     * and makes future adjustments easier.
     */
    private static final int EXECUTIVE_SCORE = 40;
    private static final int MANAGER_SCORE = 25;
    private static final int DEFAULT_ROLE_SCORE = 10;

    private static final int LARGE_COMPANY_SCORE = 25;
    private static final int MEDIUM_COMPANY_SCORE = 20;
    private static final int SMALL_COMPANY_SCORE = 5;

    private static final int HOT_THRESHOLD = 60;
    private static final int WARM_THRESHOLD = 35;
    
    
    
       /**
     * Runs the event simulation or prints the stored history.
     * With {@code --history}, the program skips lead creation and model requests.
     *
     * @param args command-line arguments, optionally including {@code --history}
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
	* Simulates one lead's participation in the event.
	* Stores six interactions and one meeting under the ID assigned
	* when the lead is saved.
	*
	* @param db database used to record the simulation
	* @param llm client used to suggest topics and personalize the invitation
	* @param event event that determines the contact and meeting dates
	* @param lead person to qualify and invite
	* @param out destination for the current lead's report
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

	    db.saveMeeting(meeting);

	    db.updateLeadStatus(
		    leadId,
		    LeadStatus.MEETING_SCHEDULED
	    );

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

	    int total() {
		return role + company;
	    }
	    

	/**
         * Adds the role and company size scores.
         *
         * @return total qualification points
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
	* Scores the lead by job title and company size.
	* Matches whole words so the letters "cto" in "director"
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
	* Holds the result of the two model requests.
	* A valid profile remains available if the second request fails.
	*
	* @param profile suggested topics, or {@code null} if unavailable
	* @param sentence validated sentence, or an empty string for the template
	* @param warning diagnostic for the report, or {@code null} on success
	*/
	record Personalization(
		LeadProfile profile,
		String sentence,
		String warning
	) {}
	
	
	
	/**
	* Requests a profile, then uses its first interest to draft a sentence.
	* If the profile is unavailable, skips the second request.
	* If either step fails, keeps the diagnostic out of the invitation.
	*
	* @param llm client used for both requests
	* @param event event described in the prompts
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
     * Extracts the first complete sentence with the expected company opening.
     * Rejects incomplete text and placeholders enclosed in square brackets.
     *
     * @param lead lead whose company must appear in the opening
     * @param reply model response to the invitation prompt
     * @return the accepted sentence, including its final period
     * @throws IllegalStateException if the opening or the sentence is invalid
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
     * Builds the invitation from the lead's first name and the event details.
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
