package com.takehome.replica.replication;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.takehome.replica.events.ScoreUpdateEvent;
import com.takehome.replica.store.ReplicaGameStore;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Background SSE replication client:
 * - Bootstrap: fetch Core snapshot and seed local store
 * - Connect to Core SSE stream and parse events as they arrive
 * - On error/disconnect: backoff, re-bootstrap, and reconnect
 *
 * Parsing notes:
 * - Each SSE event is delimited by a blank line
 * - We only read the 'data:' lines and deserialize into ScoreUpdateEvent
 * - ObjectMapper is injected from Spring to support Java Time deserialization
 */
@Component
public class SseReplicationClient {
	private static final Logger log = LoggerFactory.getLogger(SseReplicationClient.class);

	private final ReplicaConfig config;
	private final ReplicaGameStore store;
	private final CoreClient coreClient;
	private final ObjectMapper objectMapper;

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10))
			.build();

	private volatile boolean running = false;

	public SseReplicationClient(ReplicaConfig config, ReplicaGameStore store, CoreClient coreClient, ObjectMapper objectMapper) {
		this.config = config;
		this.store = store;
		this.coreClient = coreClient;
		this.objectMapper = objectMapper;
	}

	public void start() {
		if (running) return;
		running = true;
		Thread background = new Thread(this::runLoop, "sse-replication");
		background.setDaemon(true);
		background.start();
	}

	private void runLoop() {
		while (running) {
			try {
				log.info("Fetching snapshot from core...");
				var snapshot = coreClient.fetchSnapshot();
				if (snapshot == null) {
					log.warn("Snapshot response is null; retrying shortly");
					sleep(1000);
					continue;
				}
				store.clearAndSeed(snapshot.games());
				long lastEventId = snapshot.lastEventId();
				log.info("Loaded {} games, lastEventId={}", snapshot.games().size(), lastEventId);

				String url = config.coreBaseUrl() + "/api/core/stream";
				HttpRequest request = HttpRequest.newBuilder()
						.uri(URI.create(url))
						.header("Accept", "text/event-stream")
						.timeout(Duration.ofMinutes(5))
						.GET()
						.build();
				log.info("Connecting SSE: {}", url);
				HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
				if (response.statusCode() != 200) {
					log.warn("SSE status {} - retrying", response.statusCode());
					sleep(1000);
					continue;
				}
				try (InputStream is = response.body();
						 BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
					readSseStream(reader);
				}
			} catch (Exception e) {
				log.warn("Replication error: {}. Reconnecting after delay.", e.toString());
				sleep(1000);
			}
		}
	}

	/**
	 * Read SSE lines until the underlying connection closes.
	 * Accumulates one event at a time and passes it to processEvent().
	 */
	private void readSseStream(BufferedReader reader) throws Exception {
		List<String> eventLines = new ArrayList<>();
		String line;
		while ((line = reader.readLine()) != null) {
			if (line.isEmpty()) {
				processEvent(eventLines);
				eventLines.clear();
				continue;
			}
			// ignore comments/keep-alives
			if (line.startsWith(":")) continue;
			eventLines.add(line);
		}
	}

	/**
	 * Extract the 'data:' field from an SSE event and apply it to the store.
	 */
	private void processEvent(List<String> lines) {
		if (lines.isEmpty()) return;
		String data = null;
		for (String l : lines) {
			int idx = l.indexOf(':');
			if (idx <= 0) continue;
			String key = l.substring(0, idx);
			String value = l.substring(idx + 1).trim();
			if ("data".equalsIgnoreCase(key)) {
				data = value;
			}
		}
		if (data == null || data.isBlank()) return;
		try {
			ScoreUpdateEvent event = objectMapper.readValue(data, ScoreUpdateEvent.class);
			store.applyEvent(event);
		} catch (Exception e) {
			log.debug("Failed to parse SSE data: {}", e.toString());
		}
	}

	private void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException ignored) {
			Thread.currentThread().interrupt();
		}
	}
}


