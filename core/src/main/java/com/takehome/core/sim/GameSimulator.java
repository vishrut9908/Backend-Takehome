package com.takehome.core.sim;

import com.takehome.core.domain.EventType;
import com.takehome.core.domain.Game;
import com.takehome.core.domain.GameStatus;
import com.takehome.core.store.EventLog;
import com.takehome.core.store.GameStateStore;
import com.takehome.core.sse.SseBroadcaster;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Simple deterministic-ish simulator that evolves games over time:
 * - Starts scheduled games
 * - Advances clock and period
 * - Applies random scoring deltas
 * Each mutation creates a new Game snapshot, appends an event, and broadcasts via SSE.
 */
@Component
public class GameSimulator {
	private final GameStateStore gameStateStore;
	private final EventLog eventLog;
	private final SseBroadcaster broadcaster;
	private final Random random = new Random();

	public GameSimulator(GameStateStore gameStateStore, EventLog eventLog, SseBroadcaster broadcaster) {
		this.gameStateStore = gameStateStore;
		this.eventLog = eventLog;
		this.broadcaster = broadcaster;
		seed();
	}

	private void seed() {
		// Initialize a few demo games for local exploration
		List<Game> seeds = List.of(
				new Game(UUID.randomUUID(), "LAL", "BOS", 0, 0, GameStatus.SCHEDULED, 1, "12:00", Instant.now()),
				new Game(UUID.randomUUID(), "NYK", "MIA", 0, 0, GameStatus.SCHEDULED, 1, "12:00", Instant.now()),
				new Game(UUID.randomUUID(), "GSW", "DAL", 0, 0, GameStatus.SCHEDULED, 1, "12:00", Instant.now())
		);
		for (Game g : seeds) {
			gameStateStore.upsert(g);
			var ev = eventLog.append(g, EventType.GAME_CREATED);
			broadcaster.broadcast(ev);
		}
	}

	@Scheduled(fixedRate = 1500)
	public void tick() {
		for (Game g : gameStateStore.getAll()) {
			Game updated = evolve(g);
			if (updated != g) {
				gameStateStore.upsert(updated);
				var ev = eventLog.append(updated, classifyChange(g, updated));
				broadcaster.broadcast(ev);
			}
		}
	}

	private EventType classifyChange(Game oldG, Game newG) {
		if (oldG.status() != newG.status()) return EventType.STATUS_CHANGED;
		if (oldG.period() != newG.period()) return EventType.PERIOD_CHANGED;
		if (oldG.homeScore() != newG.homeScore() || oldG.awayScore() != newG.awayScore()) return EventType.SCORE_CHANGED;
		return EventType.CLOCK_UPDATED;
	}

	private Game evolve(Game g) {
		if (g.status() == GameStatus.SCHEDULED) {
			// Randomly start games
			if (random.nextDouble() < 0.3) {
				return new Game(g.id(), g.homeTeam(), g.awayTeam(), 0, 0, GameStatus.IN_PROGRESS, 1, "12:00", Instant.now());
			}
			return g;
		}
		if (g.status() == GameStatus.IN_PROGRESS) {
			int home = g.homeScore();
			int away = g.awayScore();
			int period = g.period();
			String clock = g.clock();
			// Random scoring
			if (random.nextDouble() < 0.4) {
				if (random.nextBoolean()) home += 2; else away += 2;
			}
			// Clock and period change
			String newClock = decrementClock(clock);
			int newPeriod = period;
			GameStatus newStatus = GameStatus.IN_PROGRESS;
			if ("00:00".equals(newClock)) {
				newPeriod = period + 1;
				newClock = "12:00";
				if (newPeriod > 4) {
					newStatus = GameStatus.FINAL;
				}
			}
			return new Game(g.id(), g.homeTeam(), g.awayTeam(), home, away, newStatus, newPeriod, newClock, Instant.now());
		}
		return g;
	}

	private String decrementClock(String clock) {
		// mm:ss format
		try {
			String[] parts = clock.split(":");
			int mm = Integer.parseInt(parts[0]);
			int ss = Integer.parseInt(parts[1]);
			int total = mm * 60 + ss;
			total = Math.max(0, total - (10 + random.nextInt(15))); // subtract 10-24 seconds
			int nm = total / 60;
			int ns = total % 60;
			return String.format("%02d:%02d", nm, ns);
		} catch (Exception e) {
			return "12:00";
		}
	}
}


