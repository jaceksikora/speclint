package com.speclint.review;

import java.io.IOException;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okio.BufferedSink;
import org.springframework.ai.anthropic.http.okhttp.AnthropicHttpClientBuilderCustomizer;
import org.springframework.ai.anthropic.http.okhttp.SpringAiAnthropicHttpClient;
import org.springframework.stereotype.Component;

/**
 * Keeps one click to one paid request. OkHttp repeats some failed requests by itself, whatever the retry setting
 * says, but never one whose body can be sent only once.
 */
@Component
class SingleRequestCustomizer implements AnthropicHttpClientBuilderCustomizer {

	@Override
	public void customize(SpringAiAnthropicHttpClient.Builder builder) {
		builder.interceptor(chain -> {
			Request request = chain.request();
			RequestBody body = request.body();
			return chain.proceed(body == null ? request
					: request.newBuilder().method(request.method(), new OneShotBody(body)).build());
		});
	}

	private static final class OneShotBody extends RequestBody {

		private final RequestBody body;

		OneShotBody(RequestBody body) {
			this.body = body;
		}

		@Override
		public boolean isOneShot() {
			return true;
		}

		@Override
		public MediaType contentType() {
			return this.body.contentType();
		}

		@Override
		public long contentLength() throws IOException {
			return this.body.contentLength();
		}

		@Override
		public void writeTo(BufferedSink sink) throws IOException {
			this.body.writeTo(sink);
		}

	}

}
