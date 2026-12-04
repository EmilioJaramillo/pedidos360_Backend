package com.duoc.suspel.kafkaadmin.controller;

import com.duoc.suspel.kafkaadmin.dto.ConfigTopicRequest;
import com.duoc.suspel.kafkaadmin.dto.CrearTopicRequest;
import com.duoc.suspel.kafkaadmin.dto.ParticionesRequest;
import com.duoc.suspel.kafkaadmin.dto.ReglasValidacion;
import com.duoc.suspel.kafkaadmin.dto.RetencionRequest;
import com.duoc.suspel.kafkaadmin.dto.TopicDetalle;
import com.duoc.suspel.kafkaadmin.dto.TopicResumen;
import com.duoc.suspel.kafkaadmin.service.KafkaAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kafka/topics")
public class TopicController {

	private final KafkaAdminService service;

	public TopicController(KafkaAdminService service) {
		this.service = service;
	}

	@GetMapping
	public List<TopicResumen> listar() {
		return service.listarTopicos();
	}

	@GetMapping("/{nombre}")
	public TopicDetalle consultar(
			@PathVariable @Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre) {
		return service.consultarTopico(nombre);
	}

	@PostMapping
	public ResponseEntity<TopicResumen> crear(@Valid @RequestBody CrearTopicRequest request) {
		TopicResumen topico = service.crearTopico(request);
		return ResponseEntity.created(URI.create("/api/kafka/topics/" + topico.nombre())).body(topico);
	}

	@PatchMapping("/{nombre}/retention")
	public TopicDetalle actualizarRetencion(
			@PathVariable @Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre,
			@Valid @RequestBody RetencionRequest request) {
		return service.actualizarRetencion(nombre, request.retentionMs());
	}

	@PatchMapping("/{nombre}/config")
	public TopicDetalle actualizarConfig(
			@PathVariable @Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre,
			@Valid @RequestBody ConfigTopicRequest request) {
		return service.actualizarConfig(nombre, request.configs());
	}

	@PatchMapping("/{nombre}/partitions")
	public TopicDetalle aumentarParticiones(
			@PathVariable @Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre,
			@Valid @RequestBody ParticionesRequest request) {
		return service.aumentarParticiones(nombre, request.total());
	}

	@DeleteMapping("/{nombre}")
	public ResponseEntity<Void> eliminar(
			@PathVariable @Pattern(regexp = ReglasValidacion.TOPICO, message = ReglasValidacion.TOPICO_MENSAJE) String nombre) {
		service.eliminarTopico(nombre);
		return ResponseEntity.noContent().build();
	}
}
