#!/usr/bin/env bash
# Crea los topicos de Pedidos360 de forma idempotente (--if-not-exists) y deja aplicada su configuracion.
# Se ejecuta automaticamente en el contenedor kafka-init; tambien puede correrse a mano:
#   docker compose run --rm kafka-init
set -euo pipefail

BOOTSTRAP="${BOOTSTRAP:-kafka1:29092,kafka2:29092,kafka3:29092}"
PARTICIONES=3
REPLICAS=3

crear() {
  local topico="$1" configuracion="$2"
  echo ">> ${topico} (${PARTICIONES} particiones, RF=${REPLICAS}) ${configuracion}"
  kafka-topics --bootstrap-server "$BOOTSTRAP" --create --if-not-exists \
    --topic "$topico" --partitions "$PARTICIONES" --replication-factor "$REPLICAS"
  # alter deja la configuracion igual aunque el topico ya existiera (despliegue replicable).
  kafka-configs --bootstrap-server "$BOOTSTRAP" --alter --entity-type topics \
    --entity-name "$topico" --add-config "$configuracion"
}

# 1) Historial de movimientos de inventario: se conserva 7 dias para analitica y reproceso.
crear suspel.inventario.movimientos \
  "cleanup.policy=delete,retention.ms=604800000,min.insync.replicas=2,segment.ms=86400000"

# 2) Estado actual de stock por producto: topico compactado (ultimo valor por clave = productoId).
#    Permite reconstruir el stock completo leyendo desde el inicio.
crear suspel.inventario.estado \
  "cleanup.policy=compact,min.insync.replicas=2,min.cleanable.dirty.ratio=0.1,segment.ms=3600000,delete.retention.ms=86400000"

# Dead Letter Topics: mensajes que no se pudieron procesar, retenidos 30 dias para revision.
crear suspel.inventario.movimientos.DLT "cleanup.policy=delete,retention.ms=2592000000,min.insync.replicas=2"
crear suspel.inventario.estado.DLT "cleanup.policy=delete,retention.ms=2592000000,min.insync.replicas=2"

echo ">> Topicos del sistema:"
kafka-topics --bootstrap-server "$BOOTSTRAP" --describe --topic 'suspel\..*'
