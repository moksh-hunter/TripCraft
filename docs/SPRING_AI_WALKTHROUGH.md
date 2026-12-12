# Grounded Spring AI assistant

TripCraft pairs Spring Boot 4.2.0 with the Spring AI 2.1.0 BOM and the `spring-ai-ollama` model module. The app starts without a model and offers rule-based assistance from the same backend tools. [Spring AI 2.1 compatibility](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/) · [Ollama integration](https://docs.spring.io/spring-ai/reference/api/chat/ollama-chat.html)

## One read-only tool per question

The controller resolves the account and trip authorization before requesting model inference. The optional Ollama adapter receives the question and a fixed list of tool schemas. It receives no saved notes, booking references, account identifiers, ledger records, or conversation history. Each tool schema accepts an empty object, and the adapter accepts only a single recognized function request with valid arguments. The service executes the selected deterministic Java operation with the original request's trusted account and trip after rechecking access. The assistant renders escaped backend text and fixed links. It ignores model prose entirely.

The tools cover actual and estimated budgets, categories, readiness, schedule conflicts, itinerary by selected day, baseline SmartBudget scenarios, RouteIQ, fresh cached Open-Meteo evidence, saved interest matches, group balances, and Plan B. Suggestions link to the existing explicit preview and confirmation screens. No tool writes travel data or retrieves unrestricted SQL, URLs, files, or credentials. Order-independent category totals are aggregated in Java streams or SQL and monetary values continue to use BigDecimal. The weather tool reads already-fresh cached forecast signals and links to the provider timestamp on the trip forecast page.

## Why use ChatModel

`ChatClient` can manage a tool loop and layer advisors for memory and validation. TripCraft uses Spring AI's lower-level `ChatModel` contract to bound execution to a single model request and to validate the structured tool-call response itself. No second model response is necessary because the UI renders the Java evidence directly. No database transaction spans inference. TripCraft stores no assistant history. If no tool is selected or the local provider is busy, times out, or fails, the current request returns labeled rule-based assistance.

## Optional local inference

Set `TRIPCRAFT_ASSISTANT_OLLAMA_ENABLED=true` and `TRIPCRAFT_ASSISTANT_OLLAMA_MODEL` to an already installed local tool-capable tag. TripCraft connects only to `http://127.0.0.1:11434`, follows no redirects, and performs no pulls. Configure Ollama with `OLLAMA_NO_CLOUD=1`, bind it to loopback, and set `OLLAMA_MODELS` to a directory on the development drive before manually provisioning weights. Restart the application to apply the settings.

One small evaluation candidate is Ollama's Apache-2.0 `qwen3:1.7b` tag, listed at 1.4 GB and supporting tool calls. Allow at least 2 GB for the weights and space for runtime context and concurrent processes. Memory consumption depends on quantization, backend, and context. The app uses a 2,048-token context, a 96-token response ceiling, two concurrent inference permits, a two-second connection deadline, an eight-second response timeout, and no automatic retry. Stub tests check the provider contract without downloaded weights. Live model quality and workstation performance require a separately provisioned Ollama installation. [Model listing and license](https://ollama.com/library/qwen3:1.7b) · [Ollama local configuration](https://docs.ollama.com/faq)

## Release demonstration

Verify a local listener and installed model before enabling Spring AI. For Windows the official installer and model-directory instructions are documented by Ollama. No inference runtime or model weights are included in the release container. [Ollama installation](https://docs.ollama.com/windows)
