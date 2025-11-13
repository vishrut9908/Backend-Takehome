package com.takehome.core.api;

import com.takehome.core.domain.EventType;
import com.takehome.core.domain.Game;
import com.takehome.core.domain.GameStatus;
import com.takehome.core.store.EventLog;
import com.takehome.core.store.GameStateStore;
import com.takehome.core.sse.SseBroadcaster;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dev-only admin API to manually mutate a game's snapshot.
 * Useful for demo/testing: publishes through normal append+broadcast flow.
 */
@RestController
@RequestMapping("/api/core/admin")
@Tag(name = "Core Admin APIs")
public class AdminController {
	private final GameStateStore gameStateStore;
	private final EventLog eventLog;
	private final SseBroadcaster broadcaster;

	public AdminController(GameStateStore gameStateStore, EventLog eventLog, SseBroadcaster broadcaster) {
		this.gameStateStore = gameStateStore;
		this.eventLog = eventLog;
		this.broadcaster = broadcaster;
	}

	public record ScoreUpdateRequest(
			UUID gameId,
			Integer homeDelta,
			Integer awayDelta,
			GameStatus status,
			Integer periodDelta,
			String clock
	) {}

	@Operation(summary = "Push a manual update to a game's snapshot (dev/test only)")
	@PostMapping("/score")
	public ResponseEntity<?> pushScore(@RequestBody ScoreUpdateRequest req) {
		if (req == null || req.gameId() == null) {
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("gameId is required");
		}
		Optional<Game> maybe = gameStateStore.get(req.gameId());
		if (maybe.isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body("game not found");
		}
		Game g = maybe.get();
		int home = g.homeScore() + (req.homeDelta() == null ? 0 : req.homeDelta());
		int away = g.awayScore() + (req.awayDelta() == null ? 0 : req.awayDelta());
		GameStatus status = req.status() != null ? req.status() : g.status();
		int period = g.period() + (req.periodDelta() == null ? 0 : req.periodDelta());
		String clock = req.clock() != null ? req.clock() : g.clock();

		Game updated = new Game(g.id(), g.homeTeam(), g.awayTeam(), home, away, status, period, clock, Instant.now());
		gameStateStore.upsert(updated);

		EventType type = determineType(g, updated);
		var ev = eventLog.append(updated, type);
		broadcaster.broadcast(ev);
		return ResponseEntity.ok(updated);
	}

	private EventType determineType(Game before, Game after) {
		if (before.status() != after.status()) return EventType.STATUS_CHANGED;
		if (before.period() != after.period()) return EventType.PERIOD_CHANGED;
		if (before.homeScore() != after.homeScore() || before.awayScore() != after.awayScore()) return EventType.SCORE_CHANGED;
		return EventType.CLOCK_UPDATED;
	}
}


