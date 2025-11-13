package com.takehome.replica.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Replica's copy of a game's snapshot. Deserialized from Core snapshots/SSE.
 * Immutable record to avoid accidental partial updates.
 */
public record Game(
		UUID id,
		String homeTeam,
		String awayTeam,
		int homeScore,
		int awayScore,
		GameStatus status,
		int period,
		String clock,
		Instant lastUpdatedAt
) { }


