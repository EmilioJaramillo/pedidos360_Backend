package com.duoc.suspel.procesador.streaming.metricas;

import com.duoc.suspel.procesador.streaming.evento.TipoMovimiento;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Movimiento consumido desde Kafka. eventoId es la clave primaria: una relectura no duplica registros. */
@Entity
@Table(name = "kafka_movimiento")
public class MovimientoRegistro {

	@Id
	private String eventoId;

	@Enumerated(EnumType.STRING)
	private TipoMovimiento tipo;

	private Long productoId;
	private String nombre;
	private String imo;
	private String bodega;
	private Integer cantidadAnterior;
	private Integer cantidadNueva;
	private Integer variacion;
	private String usuario;
	private Instant fecha;
	private int particion;
	private long offsetKafka;
	private Instant procesadoEn;

	protected MovimientoRegistro() {
	}

	public MovimientoRegistro(String eventoId, TipoMovimiento tipo, Long productoId, String nombre, String imo,
			String bodega, Integer cantidadAnterior, Integer cantidadNueva, Integer variacion, String usuario,
			Instant fecha, int particion, long offsetKafka, Instant procesadoEn) {
		this.eventoId = eventoId;
		this.tipo = tipo;
		this.productoId = productoId;
		this.nombre = nombre;
		this.imo = imo;
		this.bodega = bodega;
		this.cantidadAnterior = cantidadAnterior;
		this.cantidadNueva = cantidadNueva;
		this.variacion = variacion;
		this.usuario = usuario;
		this.fecha = fecha;
		this.particion = particion;
		this.offsetKafka = offsetKafka;
		this.procesadoEn = procesadoEn;
	}

	public String getEventoId() {
		return eventoId;
	}

	public TipoMovimiento getTipo() {
		return tipo;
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

	public Integer getCantidadAnterior() {
		return cantidadAnterior;
	}

	public Integer getCantidadNueva() {
		return cantidadNueva;
	}

	public Integer getVariacion() {
		return variacion;
	}

	public String getUsuario() {
		return usuario;
	}

	public Instant getFecha() {
		return fecha;
	}

	public int getParticion() {
		return particion;
	}

	public long getOffsetKafka() {
		return offsetKafka;
	}

	public Instant getProcesadoEn() {
		return procesadoEn;
	}
}
