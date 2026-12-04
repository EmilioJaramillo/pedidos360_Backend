package com.duoc.suspel.kafkaadmin.controller;

import com.duoc.suspel.kafkaadmin.dto.GrupoDetalle;
import com.duoc.suspel.kafkaadmin.dto.GrupoResumen;
import com.duoc.suspel.kafkaadmin.dto.ReglasValidacion;
import com.duoc.suspel.kafkaadmin.dto.ResetOffsetsRequest;
import com.duoc.suspel.kafkaadmin.service.KafkaAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kafka/consumer-groups")
public class ConsumerGroupController {

	private final KafkaAdminService service;

	public ConsumerGroupController(KafkaAdminService service) {
		this.service = service;
	}

	@GetMapping
	public List<GrupoResumen> listar() {
		return service.listarGrupos();
	}

	@GetMapping("/{groupId}")
	public GrupoDetalle consultar(
			@PathVariable @Pattern(regexp = ReglasValidacion.GRUPO, message = ReglasValidacion.GRUPO_MENSAJE) String groupId) {
		return service.consultarGrupo(groupId);
	}

	@PostMapping("/{groupId}/reset-offsets")
	public GrupoDetalle reiniciarOffsets(
			@PathVariable @Pattern(regexp = ReglasValidacion.GRUPO, message = ReglasValidacion.GRUPO_MENSAJE) String groupId,
			@Valid @RequestBody ResetOffsetsRequest request) {
		return service.reiniciarOffsets(groupId, request);
	}

	@DeleteMapping("/{groupId}")
	public ResponseEntity<Void> eliminar(
			@PathVariable @Pattern(regexp = ReglasValidacion.GRUPO, message = ReglasValidacion.GRUPO_MENSAJE) String groupId) {
		service.eliminarGrupo(groupId);
		return ResponseEntity.noContent().build();
	}
}
