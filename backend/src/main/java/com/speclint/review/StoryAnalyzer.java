package com.speclint.review;

import java.io.InterruptedIOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.EnforcedSpendLimitReachedException;
import com.anthropic.models.messages.OutputConfig;
import com.speclint.review.AnalysisFailedException.Kind;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Sends one story to Claude, in one call. Logs only fixed codes, times and token counts: never the story, the
 * prompt, the answer or an exception, because each of them can contain story text.
 */
@Component
class StoryAnalyzer {

	private static final Logger log = LoggerFactory.getLogger(StoryAnalyzer.class);

	private final AnthropicChatModel chatModel;

	private final boolean available;

	StoryAnalyzer(AnthropicChatModel chatModel, @Value("${spring.ai.anthropic.api-key}") String apiKey,
			@Value("${ANTHROPIC_LOG:}") String libraryLogging) {
		this.chatModel = chatModel;
		boolean configured = !apiKey.isBlank() && !apiKey.equals("not-configured");
		// With this variable, the Anthropic library prints stories and answers itself, past our log settings.
		boolean printsStories = !libraryLogging.isBlank();
		if (printsStories) {
			log.warn("Story analysis is off: ANTHROPIC_LOG is set. Remove it and restart.");
		}
		this.available = configured && !printsStories;
	}

	/** The outcome, with the name of the model that produced it. */
	record Analysis(AnalysisOutcome outcome, String model) {
	}

	/** Whether an API key is set and stories stay out of the logs. Otherwise nothing is sent. */
	boolean isAvailable() {
		return this.available;
	}

	Analysis analyze(String story) {
		if (!this.available) {
			log.warn("Analysis failed: kind={} reason=SWITCHED_OFF", Kind.UNAVAILABLE);
			throw new AnalysisFailedException(Kind.UNAVAILABLE);
		}
		long start = System.nanoTime();
		ChatResponse response = call(story, start);
		Analysis analysis = read(response, start);
		log.info("Analysis completed: {}", details(response, start));
		return analysis;
	}

	private ChatResponse call(String story, long start) {
		// Starting from the configured options keeps the model, token limit and timeout.
		AnthropicChatOptions options = this.chatModel.getOptions()
			.mutate()
			.effort(OutputConfig.Effort.LOW)
			.outputSchema(AnalysisPrompt.SCHEMA)
			.build();
		try {
			return this.chatModel.call(new Prompt(List.of(new SystemMessage(AnalysisPrompt.SYSTEM),
					new UserMessage(AnalysisPrompt.userMessage(story))), options));
		}
		catch (AnthropicServiceException ex) {
			Kind kind = kindOf(ex);
			log.warn("Analysis failed: kind={} status={} type={} code={} requestId={} durationMs={}", kind,
					ex.statusCode(), code(ex.type().map(Object::toString)), code(ex.errorCode()), code(ex.requestId()),
					millisSince(start));
			throw new AnalysisFailedException(kind, kind == Kind.BUSY ? retryAfter(ex) : null);
		}
		catch (AnthropicIoException ex) {
			boolean timeout = ex.getCause() instanceof InterruptedIOException;
			Kind kind = timeout ? Kind.TIMEOUT : Kind.UNAVAILABLE;
			log.warn("Analysis failed: kind={} reason={} durationMs={}", kind, timeout ? "TIMEOUT" : "NO_CONNECTION",
					millisSince(start));
			throw new AnalysisFailedException(kind);
		}
		catch (RuntimeException ex) {
			log.warn("Analysis failed: kind={} reason=UNEXPECTED durationMs={}", Kind.UNAVAILABLE, millisSince(start));
			throw new AnalysisFailedException(Kind.UNAVAILABLE);
		}
	}

	private static Analysis read(ChatResponse response, long start) {
		Generation result = response.getResult();
		if (result == null) {
			throw invalid("EMPTY", response, start);
		}
		// A refused or cut-off answer can still contain valid JSON, so check this first.
		String stopReason = result.getMetadata().getFinishReason();
		if (!"end_turn".equals(stopReason)) {
			throw invalid(switch (stopReason) {
				case "refusal" -> "REFUSED";
				case "max_tokens" -> "CUT_OFF";
				case null, default -> "UNEXPECTED_STOP";
			}, response, start);
		}
		String text = result.getOutput().getText();
		if (text == null || text.isBlank()) {
			throw invalid("EMPTY", response, start);
		}
		try {
			return new Analysis(AnalysisParser.parse(text), response.getMetadata().getModel());
		}
		catch (InvalidAnalysisException ex) {
			throw invalid(ex.reason().name(), response, start);
		}
	}

	private static AnalysisFailedException invalid(String reason, ChatResponse response, long start) {
		log.warn("Analysis failed: kind={} reason={} {}", Kind.INVALID, reason, details(response, start));
		return new AnalysisFailedException(Kind.INVALID);
	}

	private static Kind kindOf(AnthropicServiceException ex) {
		return switch (ex) {
			// Also a 429, but it lasts until the spending limit resets, so retrying soon doesn't help.
			case EnforcedSpendLimitReachedException _ -> Kind.UNAVAILABLE;
			case RateLimitException _ -> Kind.BUSY;
			case InternalServerException _ -> Kind.BUSY;
			default -> Kind.UNAVAILABLE;
		};
	}

	private static Duration retryAfter(AnthropicServiceException ex) {
		return ex.headers()
			.values("retry-after")
			.stream()
			.filter(value -> value.matches("\\d{1,6}"))
			.findFirst()
			.map(seconds -> Duration.ofSeconds(Long.parseLong(seconds)))
			.orElse(null);
	}

	private static String details(ChatResponse response, long start) {
		Usage usage = response.getMetadata().getUsage();
		return "durationMs=%d inputTokens=%d outputTokens=%d".formatted(millisSince(start), usage.getPromptTokens(),
				usage.getCompletionTokens());
	}

	/** Lets through only short identifiers, so a provider field can't carry free text into the log. */
	private static String code(Optional<String> value) {
		return value.filter(text -> text.matches("[A-Za-z0-9_-]{1,64}")).orElse("none");
	}

	private static long millisSince(long start) {
		return Duration.ofNanos(System.nanoTime() - start).toMillis();
	}

}
