package com.takehome.core.api;

import com.takehome.core.domain.Game;
import com.takehome.core.events.ScoreUpdateEvent;
import com.takehome.core.store.EventLog;
import com.takehome.core.store.GameStateStore;
import com.takehome.core.sse.SseBroadcaster;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Collection;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Core read APIs:
 * - Snapshot: full current state with lastEventId for bootstrap
 * - Stream: Server-Sent Events for live updates (score-update)
 */
@RestController
@RequestMapping("/api/core")
@Tag(name = "Core APIs")
public class CoreController {
	private final GameStateStore gameStateStore;
	private final EventLog eventLog;
	private final SseBroadcaster broadcaster;

	public CoreController(GameStateStore gameStateStore, EventLog eventLog, SseBroadcaster broadcaster) {
		this.gameStateStore = gameStateStore;
		this.eventLog = eventLog;
		this.broadcaster = broadcaster;
	}

	public record SnapshotResponse(List<Game> games, long lastEventId) {}

	@Operation(summary = "Snapshot of all games and lastEventId for bootstrapping")
	@GetMapping(value = "/snapshot", produces = MediaType.APPLICATION_JSON_VALUE)
	public SnapshotResponse snapshot() {
		Collection<Game> all = gameStateStore.getAll();
		return new SnapshotResponse(List.copyOf(all), eventLog.getLastEventId());
	}

	@Operation(summary = "Server-Sent Events stream of score updates")
	@GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter stream() {
		// 30 minutes timeout; replicas reconnect on completion/error.
		return broadcaster.register(30 * 60 * 1000L);
	}
}


