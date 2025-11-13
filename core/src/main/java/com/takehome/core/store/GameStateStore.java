package com.takehome.core.store;

import com.takehome.core.domain.Game;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Thread-safe in-memory store for the canonical game state.
 * Core writes into this store; replicas never access it directly.
 */
@Component
public class GameStateStore {
	private final Map<UUID, Game> gamesById = new ConcurrentHashMap<>();

	/**
	 * Returns a view of all current games.
	 */
	public Collection<Game> getAll() {
		return gamesById.values();
	}

	/**
	 * Lookup a game by its id.
	 */
	public Optional<Game> get(UUID id) {
		return Optional.ofNullable(gamesById.get(id));
	}

	/**
	 * Create or replace a game's snapshot.
	 */
	public void upsert(Game game) {
		gamesById.put(game.id(), game);
	}
}


