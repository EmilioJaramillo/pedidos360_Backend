package com.duoc.suspel.kafkaadmin.controller;

import com.duoc.suspel.kafkaadmin.dto.ClusterResponse;
import com.duoc.suspel.kafkaadmin.service.KafkaAdminService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kafka/cluster")
public class ClusterController {

	private final KafkaAdminService service;

	public ClusterController(KafkaAdminService service) {
		this.service = service;
	}

	/** Brokers vivos y controller: util para mostrar el failover al detener un broker. */
	@GetMapping
	public ClusterResponse describir() {
		return service.describirCluster();
	}
}
