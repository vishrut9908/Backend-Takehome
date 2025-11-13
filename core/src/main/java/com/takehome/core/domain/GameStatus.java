package com.takehome.core.domain;

/**
 * Lifecycle of a game. Replicas rely on these discrete states for display logic.
 */
public enum GameStatus {
	SCHEDULED,
	IN_PROGRESS,
	FINAL
}


