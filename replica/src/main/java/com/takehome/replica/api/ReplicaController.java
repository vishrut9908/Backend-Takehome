package com.takehome.replica.api;

import com.takehome.replica.domain.Game;
import com.takehome.replica.store.ReplicaGameStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only APIs served from the replica's in-memory state.
 * These endpoints are safe to put behind a load balancer.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Replica APIs")
public class ReplicaController {
	private final ReplicaGameStore store;

	public ReplicaController(ReplicaGameStore store) {
		this.store = store;
	}

	@Operation(summary = "List current games from replica state")
	@GetMapping("/games")
	public List<Game> listGames() {
		return List.copyOf(store.getAll());
	}

	@Operation(summary = "Get a game by id from replica state")
	@GetMapping("/games/{id}")
	public ResponseEntity<Game> getGame(@PathVariable("id") UUID id) {
		Optional<Game> game = store.get(id);
		return game.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
	}
}


