package com.takehome.core.store;

import com.takehome.core.domain.EventType;
import com.takehome.core.domain.Game;
import com.takehome.core.events.ScoreUpdateEvent;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/**
 * Bounded in-memory event log (ring buffer).
 * - Holds the most recent N events for observability and possible future catch-up.
 * - Not required by replicas in SSE mode, but used to:
 *   - include lastEventId in snapshots
 *   - broadcast admin/simulator updates consistently
 */
@Component
public class EventLog {
	private static final int DEFAULT_MAX_EVENTS = 10_000;

	private final int maxEvents;
	private final Deque<ScoreUpdateEvent> ring = new ArrayDeque<>();
	private final AtomicLong nextEventId = new AtomicLong(0);

	public EventLog() {
		this(DEFAULT_MAX_EVENTS);
	}

	public EventLog(int maxEvents) {
		this.maxEvents = Math.max(100, maxEvents);
	}

	/**
	 * Append a new immutable event for the given snapshot and type.
	 * Evicts the oldest event if capacity is exceeded.
	 */
	public synchronized ScoreUpdateEvent append(Game snapshot, EventType type) {
		long id = nextEventId.incrementAndGet();
		ScoreUpdateEvent event = new ScoreUpdateEvent(id, snapshot.id(), type, snapshot, Instant.now());
		ring.addLast(event);
		if (ring.size() > maxEvents) {
			ring.removeFirst();
		}
		return event;
	}

	/**
	 * @return the highest published event id.
	 */
	public synchronized long getLastEventId() {
		return nextEventId.get();
	}

	/**
	 * @return the first retained event id in the buffer, or lastEventId if empty.
	 */
	public synchronized long getTailEventId() {
		ScoreUpdateEvent first = ring.peekFirst();
		return first == null ? (nextEventId.get()) : first.eventId();
	}

	/**
	 * Return up to {@code limit} events newer than the given event id.
	 * Note: kept for parity with a possible long-poll mode; not used by SSE flow.
	 */
	public synchronized Collection<ScoreUpdateEvent> recentSince(long lastEventId, int limit) {
		List<ScoreUpdateEvent> result = new ArrayList<>();
		for (ScoreUpdateEvent e : ring) {
			if (e.eventId() > lastEventId) {
				result.add(e);
				if (result.size() >= limit) {
					break;
				}
			}
		}
		return result;
	}
}


