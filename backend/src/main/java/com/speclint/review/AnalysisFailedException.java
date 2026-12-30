package com.speclint.review;

import java.time.Duration;
import java.util.Optional;

/** The analysis produced no usable result. Has no cause, because provider messages can repeat the story. */
class AnalysisFailedException extends RuntimeException {

	enum Kind {

		TIMEOUT, BUSY, INVALID, UNAVAILABLE

	}

	private final Kind kind;

	private final transient Duration retryAfter;

	AnalysisFailedException(Kind kind) {
		this(kind, null);
	}

	AnalysisFailedException(Kind kind, Duration retryAfter) {
		super(kind.name());
		this.kind = kind;
		this.retryAfter = retryAfter;
	}

	Kind kind() {
		return this.kind;
	}

	/** How long the provider asked us to wait, if it said so. */
	Optional<Duration> retryAfter() {
		return Optional.ofNullable(this.retryAfter);
	}

}
