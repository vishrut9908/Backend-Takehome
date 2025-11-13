package com.takehome.replica.domain;

/**
 * Mirror of Core event types; used to deserialize SSE payloads.
 */
public enum EventType {
	GAME_CREATED,
	SCORE_CHANGED,
	STATUS_CHANGED,
	PERIOD_CHANGED,
	CLOCK_UPDATED,
	GAME_ENDED
}


