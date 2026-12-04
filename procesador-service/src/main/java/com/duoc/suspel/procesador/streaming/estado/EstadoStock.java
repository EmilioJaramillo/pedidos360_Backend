package com.duoc.suspel.procesador.streaming.estado;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Vista materializada del topico compactado: una fila por producto con su ultimo stock conocido. */
@Entity
@Table(name = "kafka_estado_stock")
public class EstadoStock {

	@Id
	private Long productoId;

	private String nombre;
	private String imo;
	private String bodega;
	private Integer cantidad;
	private Integer umbralStockBajo;
	private boolean stockBajo;
	private String actualizadoPor;
	private Instant fecha;

	protected EstadoStock() {
	}

	public EstadoStock(Long productoId) {
		this.productoId = productoId;
	}

	public void actualizar(String nombre, String imo, String bodega, Integer cantidad, Integer umbralStockBajo,
			boolean stockBajo, String actualizadoPor, Instant fecha) {
		this.nombre = nombre;
		this.imo = imo;
		this.bodega = bodega;
		this.cantidad = cantidad;
		this.umbralStockBajo = umbralStockBajo;
		this.stockBajo = stockBajo;
		this.actualizadoPor = actualizadoPor;
		this.fecha = fecha;
	}

	public Long getProductoId() {
		return productoId;
	}

	public String getNombre() {
		return nombre;
	}

	public String getImo() {
		return imo;
	}

	public String getBodega() {
		return bodega;
	}

	public Integer getCantidad() {
		return cantidad;
	}

	public Integer getUmbralStockBajo() {
		return umbralStockBajo;
	}

	public boolean isStockBajo() {
		return stockBajo;
	}

	public String getActualizadoPor() {
		return actualizadoPor;
	}

	public Instant getFecha() {
		return fecha;
	}
}
