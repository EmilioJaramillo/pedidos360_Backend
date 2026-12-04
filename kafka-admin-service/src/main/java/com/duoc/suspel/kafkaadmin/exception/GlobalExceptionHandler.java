package com.duoc.suspel.kafkaadmin.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ErrorResponse> cuerpoInvalido(MethodArgumentNotValidException ex) {
		Map<String, String> campos = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors()
				.forEach(error -> campos.putIfAbsent(error.getField(), error.getDefaultMessage()));
		return responder(HttpStatus.BAD_REQUEST, "Datos de entrada invalidos", campos);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ErrorResponse> parametroInvalido(HandlerMethodValidationException ex) {
		// Con path variable validada + @Valid en el body, Spring reporta ambos aqui: el body como ParameterErrors
		Map<String, String> campos = new LinkedHashMap<>();
		ex.getParameterValidationResults().forEach(resultado -> {
			if (resultado instanceof ParameterErrors errores) {
				errores.getFieldErrors()
						.forEach(error -> campos.putIfAbsent(error.getField(), error.getDefaultMessage()));
			} else {
				campos.putIfAbsent(resultado.getMethodParameter().getParameterName(),
						resultado.getResolvableErrors().get(0).getDefaultMessage());
			}
		});
		return responder(HttpStatus.BAD_REQUEST, "Parametros invalidos", campos);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ErrorResponse> jsonInvalido(HttpMessageNotReadableException ex) {
		return responder(HttpStatus.BAD_REQUEST, "El cuerpo no es un JSON valido", Map.of());
	}

	@ExceptionHandler(SolicitudInvalidaException.class)
	ResponseEntity<ErrorResponse> solicitudInvalida(SolicitudInvalidaException ex) {
		return responder(HttpStatus.BAD_REQUEST, ex.getMessage(), Map.of());
	}

	@ExceptionHandler(RecursoNoEncontradoException.class)
	ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException ex) {
		return responder(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of());
	}

	@ExceptionHandler(RecursoEnConflictoException.class)
	ResponseEntity<ErrorResponse> conflicto(RecursoEnConflictoException ex) {
		return responder(HttpStatus.CONFLICT, ex.getMessage(), Map.of());
	}

	@ExceptionHandler(KafkaNoDisponibleException.class)
	ResponseEntity<ErrorResponse> kafkaNoDisponible(KafkaNoDisponibleException ex) {
		log.error("Kafka no disponible: {}", ex.getMessage(), ex.getCause());
		return responder(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), Map.of());
	}

	private ResponseEntity<ErrorResponse> responder(HttpStatus status, String mensaje, Map<String, String> campos) {
		return ResponseEntity.status(status)
				.body(ErrorResponse.de(status.value(), status.getReasonPhrase(), mensaje, campos));
	}
}
