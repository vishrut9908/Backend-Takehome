package com.takehome.core.domain;

/**
 * High-level categories of state transitions that can occur for a game.
 * These are useful for logging/metrics and can drive UI animations if needed.
 */
public enum EventType {
	GAME_CREATED,
	SCORE_CHANGED,
	STATUS_CHANGED,
	PERIOD_CHANGED,
	CLOCK_UPDATED,
	GAME_ENDED
}


