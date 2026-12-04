package com.duoc.suspel.kafkaadmin.dto;

/** Expresiones compartidas entre cuerpos y path variables. */
public final class ReglasValidacion {

	/** Nombres validos de Kafka; los que empiezan con "__" son internos del broker. */
	public static final String TOPICO = "^(?!__)[a-zA-Z0-9._-]{1,249}$";
	public static final String TOPICO_MENSAJE = "solo letras, numeros, '.', '_' o '-' (maximo 249) y sin prefijo '__'";

	public static final String GRUPO = "^[a-zA-Z0-9._-]{1,255}$";
	public static final String GRUPO_MENSAJE = "solo letras, numeros, '.', '_' o '-'";

	public static final String CLEANUP_POLICY = "^(delete|compact|compact,delete)$";
	public static final String CLEANUP_POLICY_MENSAJE = "debe ser delete, compact o compact,delete";

	/** Un minuto: evita borrar datos por error con retenciones minimas. */
	public static final long RETENCION_MINIMA_MS = 60_000;

	private ReglasValidacion() {
	}
}
