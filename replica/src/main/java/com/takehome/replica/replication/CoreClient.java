package com.takehome.replica.replication;

import com.takehome.replica.domain.Game;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Minimal HTTP client to talk to the Core snapshot API.
 * Uses RestTemplate for simplicity.
 */
@Component
public class CoreClient {
	private final RestTemplate restTemplate = new RestTemplate();
	private final String baseUrl;

	public CoreClient(ReplicaConfig config) {
		this.baseUrl = config.coreBaseUrl();
	}

	public record SnapshotResponse(List<Game> games, long lastEventId) {}

	public SnapshotResponse fetchSnapshot() {
		String url = baseUrl + "/api/core/snapshot";
		return restTemplate.getForObject(url, SnapshotResponse.class);
	}
}


