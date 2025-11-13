package com.takehome.core;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Core application entrypoint.
 *
 * Responsibilities:
 * - Boot the Spring context for the authoritative writer service
 * - Enable scheduling for the in-process game simulator that mutates state
 */
@SpringBootApplication
@EnableScheduling
public class CoreApplication {
	public static void main(String[] args) {
		SpringApplication.run(CoreApplication.class, args);
	}
}


