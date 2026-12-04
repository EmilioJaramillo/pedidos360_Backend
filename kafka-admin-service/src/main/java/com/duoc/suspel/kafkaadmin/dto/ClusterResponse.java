package com.duoc.suspel.kafkaadmin.dto;

import java.util.List;

public record ClusterResponse(String clusterId, int controllerId, int totalBrokers, List<Broker> brokers) {

	public record Broker(int id, String host, int puerto, String rack) {
	}
}
