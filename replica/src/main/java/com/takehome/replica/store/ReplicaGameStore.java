package com.takehome.replica.store;

import com.takehome.replica.domain.Game;
import com.takehome.replica.events.ScoreUpdateEvent;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Thread-safe in-memory read model of current games on the Replica.
 * The store is rebuilt on bootstrap and updated per SSE events.
 */
@Component
public class ReplicaGameStore {
	private final Map<UUID, Game> gamesById = new ConcurrentHashMap<>();

	/**
	 * Replace current state with a new snapshot.
	 */
	public void clearAndSeed(Collection<Game> games) {
		gamesById.clear();
		for (Game g : games) {
			gamesById.put(g.id(), g);
		}
	}

	/**
	 * Apply an incoming immutable event by replacing the game snapshot.
	 */
	public void applyEvent(ScoreUpdateEvent event) {
		gamesById.put(event.gameSnapshot().id(), event.gameSnapshot());
	}

	/**
	 * Return all current games for read APIs.
	 */
	public Collection<Game> getAll() {
		return gamesById.values();
	}

	/**
	 * Lookup a specific game by id.
	 */
	public Optional<Game> get(UUID id) {
		return Optional.ofNullable(gamesById.get(id));
	}
}


