package com.takehome.core.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Canonical snapshot of a game's state in the Core service.
 * Immutable record for clarity; updates create new instances.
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


