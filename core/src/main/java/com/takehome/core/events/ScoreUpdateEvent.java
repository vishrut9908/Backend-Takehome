package com.takehome.core.events;

import com.takehome.core.domain.EventType;
import com.takehome.core.domain.Game;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable event envelope emitted by the Core.
 * - eventId: strictly increasing, total ordering across all games
 * - gameSnapshot: full state to keep replica application idempotent and simple
 */
public record ScoreUpdateEvent(
		long eventId,
		UUID gameId,
		EventType type,
		Game gameSnapshot,
		Instant occurredAt
) { }


