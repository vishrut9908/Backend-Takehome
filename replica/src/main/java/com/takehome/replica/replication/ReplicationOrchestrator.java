package com.takehome.replica.replication;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Starts the replication client after Spring context is initialized.
 * Keeps application boot simple and ensures replication is always running.
 */
@Component
public class ReplicationOrchestrator {
	private final SseReplicationClient client;

	public ReplicationOrchestrator(SseReplicationClient client) {
		this.client = client;
	}

	@PostConstruct
	public void start() {
		client.start();
	}
}


