package com.takehome.replica.events;

import com.takehome.replica.domain.EventType;
import com.takehome.replica.domain.Game;
import java.time.Instant;
import java.util.UUID;

/**
 * Event payload received from Core over SSE or via snapshot.
 * Contains a full game snapshot for simple, idempotent updates.
 */
public record ScoreUpdateEvent(
		long eventId,
		UUID gameId,
		EventType type,
		Game gameSnapshot,
		Instant occurredAt
) { }


