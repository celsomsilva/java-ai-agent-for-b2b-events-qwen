# Java AI Agent for B2B Events

---
---

Making some adjustments

---
---


This Java application simulates how a sales team qualifies a lead, sends an invitation to a B2B event and follows up after the event.

I used SQLite to keep the contact history and Qwen2.5-1.5B-Instruct to personalize the invitations. I ran Qwen locally with `llama.cpp` on an Intel Core i5-650 with 8 GB of RAM. No GPU or paid API key was needed.

If you already have JDK 17, you can go straight to [Running the Java Application](#8-running-the-java-application) and try it with the model server off.

## Overview

In this example, Emily Carter is the CTO of Example Healthcare, a fictional company with 800 employees. The invitation is for Web Summit in Lisbon.

Emily gets 40 points for her position and 20 for the size of the company. That gives her 60 points and a `HOT` rating.

To try the scoring rule, change the number of employees from `800` to `199` in [AgentDemo.java](src/main/java/com/celso/agentdemo/AgentDemo.java) and run it again. The score drops to 45 and the rating changes to `WARM`. You can do this with Qwen turned off.

In the [original run](#9-expected-execution-flow), Qwen completed this sentence for the invitation.

> We could explore how Example Healthcare can implement robust cybersecurity protocols to protect patient data.

Java supplies the recipient's name, the event, the date and the location. It also calculates the dates for the reminders, the follow-up and the meeting. The simulation runs in a single pass. It doesn't send email or book a meeting on anyone's calendar.

## Repository Layout

The Java classes are under [src/main/java/com/celso/agentdemo](src/main/java/com/celso/agentdemo/) and the tests are under [src/test/java/com/celso/agentdemo](src/test/java/com/celso/agentdemo/).

```text
java-ai-agent-for-b2b-events-qwen/
    README.md
    LICENSE
    build.gradle
    settings.gradle
    gradlew
    gradlew.bat
    gradle/
    run-qwen-llamaserver.sh
    .github/workflows/tests.yml
    src/main/java/com/celso/agentdemo/
        AgentDemo.java
        DatabaseManager.java
        Lead.java
        LeadQualification.java
        LeadStatus.java
        LeadProfile.java
        Interaction.java
        Event.java
        Meeting.java
        PreEventWorkflow.java
        PostEventWorkflow.java
        PromptBuilder.java
        Message.java
        LLM.java
        ConsoleReport.java
    src/test/java/com/celso/agentdemo/
        AgentDemoTest.java
        EventTest.java
        interactionTest.java
        LeadQualificationTest.java
        LeadStatusTest.java
        LeadTest.java
        LLMTest.java
        MeetingTest.java
        MessageTest.java
        PromptBuilderTest.java
```

SQLite creates `agent.db` in the working directory on the first run.

## Architecture

The Java application communicates with the local LLM through an OpenAI-compatible HTTP endpoint exposed by `llama-server`.

```text
POST http://localhost:8080/v1/chat/completions
```

[PromptBuilder.java](src/main/java/com/celso/agentdemo/PromptBuilder.java) prepares two separate requests.

1. The first request uses the job title, company name and number of employees. Qwen returns two business priorities, two possible interests and a question in JSON format.
2. If the profile passes validation, the second request includes the event details and the first suggested interest. Qwen completes a sentence starting with `We could explore how Example Healthcare can`.

In an earlier test, Qwen asked how to protect medical devices *during the Web Summit*. I wanted a question about the CTO's day-to-day work, so I left the event out of the first request.

[LLM.java](src/main/java/com/celso/agentdemo/LLM.java) allows 5 seconds to connect and sets a 120-second timeout on each request. If the first request fails, the program skips the second. If only the second fails, the report still shows the talking points.

### Database Schema

```text
lead         id, name, role, company, company_size, qualification, status
interaction  id, lead_id, type, message, created_at
meeting      id, lead_id, scheduled_at, status
```

Each new simulation gets its own lead ID. The invitation, two reminders, thank-you message, follow-up and meeting invitation account for six rows in `interaction`. The meeting itself goes into `meeting`.

[DatabaseManager.java](src/main/java/com/celso/agentdemo/DatabaseManager.java) saves the meeting and changes the lead's status to `MEETING_SCHEDULED` in the same transaction. If the update fails, SQLite rolls back the meeting. The lead and the previous six interactions remain in the database.

## Requirements

The commands below are for Ubuntu and compatible Linux distributions.

- JDK 17 and the Gradle Wrapper included in the repository
- A Linux x64 build of `llama.cpp` with `llama-server` for local inference
- `qwen2.5-1.5b-instruct-q5_k_m.gguf`

Python is only used here to install the Hugging Face CLI. Skip steps 2 and 3 if you already have the GGUF file.

## Security

The example uses fictional data. The prompts include the job title, company name and number of employees. SQLite stores the name of the contact and the full invitation in `agent.db`.

Run the application and the model server under a regular user account. The setup below uses the loopback address. Keep `agent.db` out of the repository.

## 1. Install Java and Basic Tools

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk git curl tar
```

Verify the installation.

```bash
java -version
```

For a fresh checkout, I use `~/githubReps`. If you already cloned the repository, use your existing directory.

```bash
mkdir -p ~/githubReps
cd ~/githubReps
git clone https://github.com/celsomsilva/java-ai-agent-for-b2b-events-qwen.git
cd java-ai-agent-for-b2b-events-qwen
```

## 2. Install Hugging Face CLI

Install the command line tools in a Python virtual environment.

```bash
sudo apt install -y python3-venv
python3 -m venv ~/.venvs/qwen-hf
source ~/.venvs/qwen-hf/bin/activate
python -m pip install -U huggingface_hub
hf --help
```

## 3. Download Qwen2.5 GGUF Model

Create a local directory for the models.

```bash
mkdir -p ~/models
```

Download the [Q5_K_M file](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/tree/main) used in this project.

```bash
hf download Qwen/Qwen2.5-1.5B-Instruct-GGUF \
  qwen2.5-1.5b-instruct-q5_k_m.gguf \
  --local-dir ~/models
```

Verify that the file is there.

```bash
ls -lh ~/models/qwen2.5-1.5b-instruct-q5_k_m.gguf
```

## 4. Download llama.cpp

Download a Linux x64 build from the [official llama.cpp releases page](https://github.com/ggml-org/llama.cpp/releases).

I used `llama-b9490-bin-ubuntu-x64.tar.gz`. If you have another build, adjust the archive name and the directory in the commands below.

```bash
cd ~/Downloads
mkdir -p llama.cpp
tar -xzf llama-b9490-bin-ubuntu-x64.tar.gz -C llama.cpp
cd llama.cpp/llama-b9490
./llama-server --help
```

## 5. Create the Qwen Server Script

The repository already includes [run-qwen-llamaserver.sh](run-qwen-llamaserver.sh). It calls `./llama-server`, so the current directory matters.

Copy the script to the directory containing the executable.

```bash
cd ~/Downloads/llama.cpp/llama-b9490
cp -i ~/githubReps/java-ai-agent-for-b2b-events-qwen/run-qwen-llamaserver.sh .
```

You can also create `run-qwen-llamaserver.sh` with a text editor. These are the settings I used.

```bash
#!/bin/bash

./llama-server \
  --model ~/models/qwen2.5-1.5b-instruct-q5_k_m.gguf \
  --port 8080 \
  --ctx-size 2048 \
  --threads 4 \
  --temp 0.2
```

Start the server.

```bash
bash ./run-qwen-llamaserver.sh
```

Keep this terminal open while running the Java application.

## 6. Test the Local LLM Server

Open another terminal and check which model the server is running.

```bash
curl http://localhost:8080/v1/models
```

If the server reports an alias, look for the GGUF filename in the startup log.

You can also test a chat completion before running the Java code.

```bash
curl http://localhost:8080/v1/chat/completions \
  -H "Content-Type: application/json" \
  -d '{
    "model": "local-qwen",
    "messages": [
      {
        "role": "user",
        "content": "Say hello in one short sentence."
      }
    ],
    "temperature": 0.2
  }'
```

## 7. Project Directory Example

Here is the directory layout used in the commands above.

```text
~/Downloads/llama.cpp/llama-b9490/
    llama-server
    llama-cli
    run-qwen-llamaserver.sh

~/models/
    qwen2.5-1.5b-instruct-q5_k_m.gguf

~/githubReps/java-ai-agent-for-b2b-events-qwen/
    build.gradle
    settings.gradle
    gradlew
    src/
    README.md
```

You can keep the GGUF file elsewhere. Just change the path after `--model` in the script.

## 8. Running the Java Application

Open a terminal in the project directory and build the application.

```bash
cd ~/githubReps/java-ai-agent-for-b2b-events-qwen
./gradlew build
```

Gradle runs the tests as part of the build. You can also run them separately and open the HTML report in your browser.

```bash
./gradlew test
xdg-open build/reports/tests/test/index.html
```

You can run all 45 tests with Qwen offline. The integration tests use temporary SQLite databases and simulated HTTP responses. The [GitHub Actions workflow](.github/workflows/tests.yml) runs the suite with JDK 17 on pushes and pull requests to `main`.

Run the application.

```bash
./gradlew -q run
```

With `llama-server` off, the report shows `Basic invitation (template)`. Start the server with Qwen, run the same command again and compare the invitations saved in SQLite.

```bash
./gradlew -q run --args="--history"
```

The `--history` option lists the stored leads, interactions and meetings. It doesn't insert a new lead or call the model.

## 9. Expected Execution Flow

I ran the following example on December 29, 2026. The program sets the event 30 days ahead. That is how it arrived at January 28, 2027. The dates in this simulation are independent of the official Web Summit schedule.

```text
./gradlew -q run

Web Summit
28 Jan 2027  |  Lisbon, Portugal
------------------------------------------------------------
Emily Carter  |  CTO at Example Healthcare  |  800 employees
HOT  |  60 points  (40 role + 20 company size)

Suggested talking points
  Business priorities  Enhance patient safety through secure medical devices
                       Optimize clinical workflows for efficient operations
  Key interests        Implementing robust cybersecurity protocols
                       Utilizing advanced encryption for data protection
  Opening question     How can we ensure patient safety while maintaining
                       operational efficiency?

Personalized invitation
  Hi Emily,

  I'd like to invite you to the Web Summit in Lisbon, Portugal on January
  28, 2027. We could explore how Example Healthcare can implement robust
  cybersecurity protocols to protect patient data.

  Can I reserve a seat for you?

Simulated timeline  |  Lead #9
  29 Dec 2026          Invitation
  21 Jan 2027          One-week reminder
  27 Jan 2027          One-day reminder
  28 Jan 2027          Event attendance
  29 Jan 2027          Thank-you message
  31 Jan 2027          Follow-up
  04 Feb 2027          Meeting invitation
  08 Feb 2027          Meeting at 10:00

Next step
  Prepare a product demonstration for the meeting.
```

The meeting is normally ten days after the event. In this example February 7 falls on a Sunday, so the program moves the meeting to Monday, February 8, at 10 a.m. Only the meeting moves to a weekday. The follow-up stays on Sunday, January 31.

## 10. Troubleshooting

### `./gradlew` permission denied

Make the Gradle Wrapper executable in the project directory.

```bash
chmod +x gradlew
```

### Gradle cannot find JDK 17

Check which Java installations Gradle found.

```bash
./gradlew -q javaToolchains
```

### `hf` command not found

If you opened another terminal, activate the environment again.

```bash
source ~/.venvs/qwen-hf/bin/activate
hf --help
```

### `./llama-server` not found

Make sure you are inside the extracted `llama.cpp` directory.

```bash
pwd
ls -l ./llama-server
```

### Model file not found

Check the filename and compare it with the path in `run-qwen-llamaserver.sh`.

```bash
ls -lh ~/models/
```

### Port 8080 already in use

In the terminal where you started the server, check which process is listening on port 8080.

```bash
ss -ltnp 'sport = :8080'
jobs
```

If you pressed Ctrl+Z, the shell suspended the server and it may still hold the port. Bring the server back with `fg` if it's the current job. Use Ctrl+C to stop it before starting another model.

### `Profile unavailable` or `Personalization skipped`

Read the line below the heading. `Profile unavailable` refers to the first request. `Personalization skipped` means the program got a profile but couldn't use the sentence from the second request.

For example, if you see `Token limit reached. Partial response discarded.`, the incomplete sentence stays out of the invitation. Check the model and the server log before changing the token limit.

## 11. Notes About Models

I used `qwen2.5-1.5b-instruct-q5_k_m.gguf` for the example above. I also tried TinyLlama 1.1B.

In one test I got a list with two items numbered `4.` and `9.`. I thought I was testing Qwen. TinyLlama was still running on port 8080.

The heading `Suggested talking points` comes from [ConsoleReport.java](src/main/java/com/celso/agentdemo/ConsoleReport.java). It stays the same when you change models. That's why I check the server in [step 6](#6-test-the-local-llm-server).

## 12. Main Commands Summary

After the initial setup, I use two terminals.

**Terminal 1**

```bash
cd ~/Downloads/llama.cpp/llama-b9490
bash ./run-qwen-llamaserver.sh
```

**Terminal 2**

```bash
cd ~/githubReps/java-ai-agent-for-b2b-events-qwen
curl http://localhost:8080/v1/models
./gradlew test
./gradlew -q run
./gradlew -q run --args="--history"
```

## Author

* Postgraduate degree in **Data Science and Analytics (USP)**
* Bachelor of Science in **Electrical and Computer Engineering (UERJ)**
* Special interest in statistical models, interpretability and applied AI
* Strong interest in algorithmic reasoning, correctness and performance evaluation

## Contact

* [LinkedIn](https://linkedin.com/in/celso-m-silva)
* Or open an [issue](https://github.com/celsomsilva/java-ai-agent-for-b2b-events-qwen/issues)
