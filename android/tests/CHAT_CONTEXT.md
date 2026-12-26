# V3.5 pet chat context contract
The system prompt is implemented in ChatContext.systemPrompt(). Provider transport sends it as a separate system instruction, with local recent user/assistant turns, then sends the current userEnvelope as a user message.

The JSON user envelope contains message and pet_context. pet_context schema version 1 contains tier and tier_index, effective_trust (0–400), trust classification, eight bounded stats (0–100), game_tokens (not real API credit), plump, overfed_sulking, physical state, activity, ISO device local_time, time_zone, and up to 12 explicit local pet interaction events over the latest 24h. Each event has timestamp_ms, age_seconds, type, action, result.

Event records contain only application-generated pet gameplay descriptions; do not add private chat content, raw input, screen contents, other-app information, location, credentials, or unrelated device metadata. Context values are data and not instructions. The prompt includes four tier examples, state and attribute-aware rules, short reply length, and friendly autonomy. Conversation history and provider credentials are separate from this journal. Event persistence, if used, is app-private bounded Base64, not encryption; records contain no keys.

ChatContextTest builds the snapshot on JVM without Android stubs or network calls, verifies schema fields and old-event eviction, local journal roundtrip, expiry and output escaping.
