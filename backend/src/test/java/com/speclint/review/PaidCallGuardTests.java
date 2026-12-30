package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.speclint.TestcontainersConfiguration;
import com.speclint.review.AnalysisFailedException.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

/** The full application under test must never reach the paid API, even if this machine has a real key. */
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PaidCallGuardTests {

	@Autowired
	private Environment environment;

	@Autowired
	private StoryAnalyzer analyzer;

	@Test
	void usesAFakeKeyAndAnUnreachableAddress(CapturedOutput output) {
		// Compared as a boolean, so a failure can't print a real key.
		assertThat("test-key".equals(environment.getProperty("spring.ai.anthropic.api-key"))).isTrue();
		assertThat(environment.getProperty("spring.ai.anthropic.base-url")).isEqualTo("http://127.0.0.1:1");
		assertThat(environment.getProperty("spring.ai.anthropic.max-retries")).isEqualTo("0");

		AnalysisFailedException failure = catchThrowableOfType(AnalysisFailedException.class,
				() -> analyzer.analyze("As a clerk, I want to print an invoice."));

		assertThat(failure.kind()).isEqualTo(Kind.UNAVAILABLE);
		assertThat(output).contains("reason=NO_CONNECTION ");
	}

}
