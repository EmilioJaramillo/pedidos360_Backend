package com.duoc.suspel.procesador.streaming;

import com.duoc.suspel.procesador.streaming.alertas.AlertaInventario;
import com.duoc.suspel.procesador.streaming.alertas.AlertaInventarioService;
import com.duoc.suspel.procesador.streaming.estado.EstadoStockService;
import com.duoc.suspel.procesador.streaming.estado.EstadoStockService.ResumenEstado;
import com.duoc.suspel.procesador.streaming.metricas.MetricasInventarioService;
import com.duoc.suspel.procesador.streaming.metricas.MetricasInventarioService.ResumenMetricas;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resultados del procesamiento Kafka. Cuelga de /api/actividad, ruta que API Gateway ya enruta a este servicio
 * con el autorizador de Cognito.
 */
@RestController
@RequestMapping("/api/actividad/streaming")
public class StreamingController {

	private final MetricasInventarioService metricas;
	private final AlertaInventarioService alertas;
	private final EstadoStockService estado;

	public StreamingController(MetricasInventarioService metricas, AlertaInventarioService alertas,
			EstadoStockService estado) {
		this.metricas = metricas;
		this.alertas = alertas;
		this.estado = estado;
	}

	/** Grupo procesador-metricas: totales por tipo, por bodega y ultimos movimientos. */
	@GetMapping("/metricas")
	public ResumenMetricas metricas() {
		return metricas.resumen();
	}

	/** Grupo procesador-alertas: alertas generadas automaticamente. */
	@GetMapping("/alertas")
	public List<AlertaInventario> alertas() {
		return alertas.listar();
	}

	/** Grupo procesador-estado: stock actual reconstruido desde el topico compactado. */
	@GetMapping("/estado")
	public ResumenEstado estado() {
		return estado.resumen();
	}
}
