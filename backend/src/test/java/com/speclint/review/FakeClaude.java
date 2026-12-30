package com.speclint.review;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;

/** A local stand-in for the Claude API, so tests never leave this machine or cost money. */
class FakeClaude implements AutoCloseable {

	interface Answer {

		void write(HttpExchange exchange) throws IOException, InterruptedException;

	}

	private static final JsonMapper JSON = new JsonMapper();

	private final HttpServer server;

	final List<String> requests = new CopyOnWriteArrayList<>();

	volatile Answer answer;

	FakeClaude() {
		try {
			this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		this.server.createContext("/", exchange -> {
			this.requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			try (exchange) {
				this.answer.write(exchange);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		});
		this.server.start();
	}

	String url() {
		return "http://127.0.0.1:" + this.server.getAddress().getPort();
	}

	void answers(int status, Map<String, String> headers, String body) {
		this.answer = exchange -> {
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("content-type", "application/json");
			headers.forEach(exchange.getResponseHeaders()::set);
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
		};
	}

	/** A normal message, with a thinking block before the text as the real model can send. */
	void answersWithText(String stopReason, String text) {
		answers(200, Map.of(), message(stopReason, List.of(
				Map.of("type", "thinking", "thinking", "", "signature", "c2ln"),
				Map.of("type", "text", "text", text))));
	}

	void answersWithError(int status, String type, String code) {
		Map<String, Object> error = code == null ? Map.of("type", type, "message", "PROVIDER-MARKER")
				: Map.of("type", type, "message", "PROVIDER-MARKER", "details", Map.of("error_code", code));
		answers(status, Map.of("request-id", "req_test123"),
				JSON.writeValueAsString(Map.of("type", "error", "error", error, "request_id", "req_test123")));
	}

	static String message(String stopReason, List<?> content) {
		return JSON.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model",
				"claude-haiku-5-5", "content", content, "stop_reason", stopReason, "usage",
				Map.of("input_tokens", 1234, "output_tokens", 567)));
	}

	/** Every rule passes, except SPEC-004. */
	static String completeAnalysis(String explanation) {
		String failed = "{\"findings\": [{\"explanation\": \"" + explanation
				+ "\", \"recommendation\": \"Add criteria.\", \"done\": true}], \"status\": \"FAILED\"}";
		return "{\"analyzable\": true, \"rejectionReason\": null, \"evaluations\": " + Stream.of(Rule.values())
			.map(rule -> "\"" + rule.id() + "\": "
					+ (rule == Rule.SPEC_004 ? failed : "{\"findings\": [], \"status\": \"PASSED\"}"))
			.collect(Collectors.joining(", ", "{", "}")) + "}";
	}

	@Override
	public void close() {
		this.server.stop(0);
	}

}
