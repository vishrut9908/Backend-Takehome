package com.takehome.replica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Replica application entrypoint.
 *
 * Starts the read-only service that:
 * - bootstraps from Core snapshot
 * - connects to Core SSE stream
 * - serves read APIs over its local in-memory model
 */
@SpringBootApplication
public class ReplicaApplication {
	public static void main(String[] args) {
		SpringApplication.run(ReplicaApplication.class, args);
	}
}


