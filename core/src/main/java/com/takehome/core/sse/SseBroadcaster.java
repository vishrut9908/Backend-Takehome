package com.takehome.core.sse;

import com.takehome.core.events.ScoreUpdateEvent;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Manages Server-Sent Events (SSE) connections and broadcasts events to all active subscribers.
 * - register(): creates a new SseEmitter with lifecycle hooks
 * - broadcast(): sends an event to each emitter; removes dead connections on failure
 */
@Component
public class SseBroadcaster {
	private static final Logger log = LoggerFactory.getLogger(SseBroadcaster.class);
	private final Map<Long, SseEmitter> emitters = new ConcurrentHashMap<>();
	private final AtomicLong emitterIds = new AtomicLong();

	public SseEmitter register(long timeoutMillis) {
		long id = emitterIds.incrementAndGet();
		SseEmitter emitter = new SseEmitter(timeoutMillis);
		emitters.put(id, emitter);

		emitter.onCompletion(() -> emitters.remove(id));
		emitter.onTimeout(() -> emitters.remove(id));
		emitter.onError(ex -> {
			log.debug("SSE emitter {} error: {}", id, ex.toString());
			emitters.remove(id);
		});
		return emitter;
	}

	public void broadcast(ScoreUpdateEvent event) {
		for (Map.Entry<Long, SseEmitter> entry : emitters.entrySet()) {
			try {
				SseEmitter.SseEventBuilder builder = SseEmitter.event()
						.id(Long.toString(event.eventId()))
						.name("score-update")
						.data(event, MediaType.APPLICATION_JSON);
				entry.getValue().send(builder);
			} catch (IOException ex) {
				emitters.remove(entry.getKey());
			}
		}
	}
}


