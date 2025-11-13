package com.takehome.replica.replication;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Replica configuration holder for Core base URL.
 * Defaults to localhost:8081; override via property 'core.base-url'.
 */
@Component
public class ReplicaConfig {
	private final String coreBaseUrl;

	public ReplicaConfig(
			@Value("${core.base-url:http://localhost:8081}") String coreBaseUrl
	) {
		this.coreBaseUrl = coreBaseUrl;
	}

	public String coreBaseUrl() {
		return coreBaseUrl;
	}
}


