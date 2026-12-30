# Java AI Agent for B2B Events with Qwen

[Português](README_PT.md) · [Run the demo](#run-the-demo) · [Local model setup](#local-model-setup) · [Case study](docs/case-solution.md)

I ran Qwen2.5-1.5B-Instruct on an **Intel Core i5-650 with 8 GB of RAM** to personalize invitations for a B2B event. In this [example](docs/sample-output.txt), the program invites Emily Carter, CTO of a healthcare company with 800 employees, to **Web Summit in Lisbon, Portugal**.

Java scores the lead and schedules the follow-up. Qwen first suggests talking points based on the executive’s role, company and headcount. **Only the second request includes the event details.** Qwen then completes one sentence for the invitation using the first suggested interest. If the reply is incomplete, Java leaves that sentence out.

The demo runs on the CPU without a paid AI API. It uses fictional data and records the simulation in SQLite. No email or calendar invitation is sent.

The image reproduces the output for lead #9 from 29 December 2026. The dates are simulated and independent of the official Web Summit schedule.

![Emily Carter scores 60 points. The report suggests a question about patient safety and shows a personalized invitation and a meeting on 8 February.](docs/demo.png)

[Plain text](docs/sample-output.txt) · [Sequence diagram](docs/architecture.png)

## Run the demo

Use **JDK 17** and the Gradle Wrapper included in this repository. The first build downloads Gradle and the Java dependencies. On Linux Mint or Ubuntu, install the prerequisites if needed.

```bash
sudo apt update
sudo apt install git openjdk-17-jdk curl tar
```

For a fresh checkout, run the following commands. If you already have a copy, start in its root directory.

```bash
git clone https://github.com/celsomsilva/java-ai-agent-for-b2b-events-qwen.git
cd java-ai-agent-for-b2b-events-qwen
```

```bash
java -version
./gradlew clean build
./gradlew -q run
```

With [Qwen running](#local-model-setup) on port 8080, the program requests a profile and a discussion sentence. With no server listening, you can still try the workflow. Look for `Basic invitation (template)`. **Each normal run adds a lead, six interactions and a meeting** to `agent.db` in the project directory, including runs that use the template.

To inspect all stored records without creating a new lead or calling Qwen, use the history command.

```bash
./gradlew -q run --args="--history"
```

The event date is 30 days after the run date. Lead IDs, dates and model suggestions can differ from the example. The program calculates the whole timeline during one run.

## Local model setup

If you already have the GGUF file and `llama-server`, skip to [Start the server](#start-the-server).

### Get the model

The example uses the [Q5_K_M file published by Qwen](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/tree/main). If you need the [Hugging Face CLI](https://huggingface.co/docs/huggingface_hub/guides/cli), install it in a virtual environment. The Java application itself does not use Python.

```bash
sudo apt install python3-venv
python3 -m venv "$HOME/.venvs/qwen-hf"
source "$HOME/.venvs/qwen-hf/bin/activate"
python -m pip install -U huggingface_hub
```

```bash
mkdir -p "$HOME/models"
hf download Qwen/Qwen2.5-1.5B-Instruct-GGUF \
  qwen2.5-1.5b-instruct-q5_k_m.gguf \
  --local-dir "$HOME/models"
```

### Get llama.cpp

Download a compatible Linux CPU build from the [llama.cpp releases](https://github.com/ggml-org/llama.cpp/releases). The example below uses build `b9490`. Adjust the archive name and the extracted directory for your build.

```bash
mkdir -p "$HOME/Downloads/llama.cpp"
tar -xzf "$HOME/Downloads/llama-b9490-bin-ubuntu-x64.tar.gz" \
  -C "$HOME/Downloads/llama.cpp"
```

### Start the server

In terminal 1, start in the repository root. The [included script](run-qwen-llamaserver.sh) calls `./llama-server` relative to the current working directory. Run it from the directory containing the binary.

```bash
repo_dir="$PWD"
cd "$HOME/Downloads/llama.cpp/llama-b9490" &&
  bash "$repo_dir/run-qwen-llamaserver.sh"
```

The script uses port `8080`, a context size of `2048` and four threads. Keep this terminal open. In terminal 2, from the project root, check which model the server reports.

```bash
curl -fsS http://127.0.0.1:8080/v1/models
```

If the endpoint shows an alias, check the GGUF filename in the server startup log. The heading `Suggested talking points` stays the same regardless of the model. After confirming the model, run `./gradlew -q run`.

To check the chat endpoint without writing a lead to SQLite, send a short request directly to the [local server](https://github.com/ggml-org/llama.cpp/blob/master/tools/server/README.md).

```bash
curl -fsS http://127.0.0.1:8080/v1/chat/completions \
  -H 'Content-Type: application/json' \
  -d '{"model":"local-qwen","messages":[{"role":"user","content":"Say hello."}],"max_tokens":24}'
```

## How it works

| Component | Responsibility |
| --- | --- |
| [AgentDemo](src/main/java/com/celso/agentdemo/AgentDemo.java) | Scores the lead, assembles the invitation and calculates the meeting date. |
| [PromptBuilder](src/main/java/com/celso/agentdemo/PromptBuilder.java) and [LLM](src/main/java/com/celso/agentdemo/LLM.java) | Send separate system and user messages to `POST /v1/chat/completions`. The first call requests a JSON profile. The second adds the event details and the first suggested interest. |
| [LeadProfile](src/main/java/com/celso/agentdemo/LeadProfile.java) | Checks the two priorities, two interests and discussion question. The topics are suggestions. The program cannot verify a company’s needs. |
| [PreEventWorkflow](src/main/java/com/celso/agentdemo/PreEventWorkflow.java) and [PostEventWorkflow](src/main/java/com/celso/agentdemo/PostEventWorkflow.java) | Calculate contact dates relative to the event. |
| [DatabaseManager](src/main/java/com/celso/agentdemo/DatabaseManager.java) | Associates every interaction and meeting with the ID assigned by SQLite. |
| [ConsoleReport](src/main/java/com/celso/agentdemo/ConsoleReport.java) | Prints the current run, including any reason for using a template. |

The [case study](docs/case-solution.md) explains the scoring rules, failure handling and how to check the saved data.

## Tests and troubleshooting

```bash
./gradlew test --rerun-tasks
xdg-open build/reports/tests/test/index.html
```

The tests use local HTTP responses and temporary databases. You can run them with the model server stopped.

[GitHub Actions](.github/workflows/tests.yml) runs the test suite on pushes and pull requests to `main` using JDK 17.

The client allows 5 seconds to connect and sets a 120-second timeout on each model request. If a request times out, Java uses the basic invitation.

SQLite saves the meeting and updates the lead status in one transaction. The test `rollsBackMeetingWhenStatusUpdateFails` forces SQLite to reject the update and checks that the lead remains `QUALIFIED` with no meeting.

| Symptom | What to check |
| --- | --- |
| `./gradlew: Permission denied` | Run `chmod +x gradlew` in the project root. |
| Gradle cannot find Java 17 | Run `./gradlew -q javaToolchains` and look for a JDK with language version 17. |
| `./llama-server: No such file or directory` | Check the directory containing the binary and the model path in the script. |
| Port 8080 is busy | Inspect `ss -ltnp 'sport = :8080'`. If you used Ctrl+Z, check `jobs` in that shell. For example, `fg %1` resumes job 1 if it is the server. |
| `Profile unavailable` | Check the server log and its support for structured JSON responses. |
| `Personalization skipped` | The profile was available, but Java rejected the second reply. A response cut short by the token limit is discarded. |

## Author and license

[Celso M. Silva](https://github.com/celsomsilva) · Electrical and Computer Engineering, UERJ · Data Science and Analytics, USP

[LinkedIn](https://linkedin.com/in/celso-m-silva) · [Issues](https://github.com/celsomsilva/java-ai-agent-for-b2b-events-qwen/issues) · [MIT license](LICENSE)
