package com.duoc.suspel.procesador.streaming.alertas;

public enum TipoAlerta {
	/** El stock quedo bajo el umbral critico (menor al umbral de stock bajo de RabbitMQ). */
	STOCK_CRITICO,
	/** El stock cayo de golpe un porcentaje igual o mayor al configurado en un solo movimiento. */
	CAIDA_BRUSCA,
	/** Se elimino un producto que aun tenia unidades en bodega. */
	BAJA_CON_STOCK
}
