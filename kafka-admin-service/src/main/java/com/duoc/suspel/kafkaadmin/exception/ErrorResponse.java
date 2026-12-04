package com.duoc.suspel.kafkaadmin.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(int status, String error, String mensaje, Map<String, String> campos, Instant fecha) {

	static ErrorResponse de(int status, String error, String mensaje, Map<String, String> campos) {
		return new ErrorResponse(status, error, mensaje, campos, Instant.now());
	}
}
