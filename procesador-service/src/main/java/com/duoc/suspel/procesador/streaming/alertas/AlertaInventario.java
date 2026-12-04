package com.duoc.suspel.procesador.streaming.alertas;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "kafka_alerta", uniqueConstraints = @UniqueConstraint(columnNames = { "eventoId", "tipo" }))
public class AlertaInventario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String eventoId;

	@Enumerated(EnumType.STRING)
	private TipoAlerta tipo;

	private Long productoId;
	private String producto;
	private String bodega;
	private String mensaje;
	private Instant fechaEvento;
	private Instant generadaEn;

	protected AlertaInventario() {
	}

	public AlertaInventario(String eventoId, TipoAlerta tipo, Long productoId, String producto, String bodega,
			String mensaje, Instant fechaEvento, Instant generadaEn) {
		this.eventoId = eventoId;
		this.tipo = tipo;
		this.productoId = productoId;
		this.producto = producto;
		this.bodega = bodega;
		this.mensaje = mensaje;
		this.fechaEvento = fechaEvento;
		this.generadaEn = generadaEn;
	}

	public Long getId() {
		return id;
	}

	public String getEventoId() {
		return eventoId;
	}

	public TipoAlerta getTipo() {
		return tipo;
	}

	public Long getProductoId() {
		return productoId;
	}

	public String getProducto() {
		return producto;
	}

	public String getBodega() {
		return bodega;
	}

	public String getMensaje() {
		return mensaje;
	}

	public Instant getFechaEvento() {
		return fechaEvento;
	}

	public Instant getGeneradaEn() {
		return generadaEn;
	}
}
