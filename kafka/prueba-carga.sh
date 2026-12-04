#!/usr/bin/env bash
# Prueba de carga del cluster Kafka (3 brokers, RF 3, min.insync.replicas 2).
# Compara dos configuraciones de productor con acks=all y mide al consumidor.
# Uso desde la carpeta del proyecto:  ./kafka/prueba-carga.sh [registros]
set -euo pipefail

# Ubicarse en la raiz del proyecto (donde estan los docker-compose)
cd "$(dirname "${BASH_SOURCE[0]}")/.."

BOOTSTRAP="kafka1:29092,kafka2:29092,kafka3:29092"
TOPIC="lab-carga-inventario"
REGISTROS="${1:-20000}"
k() { docker compose exec -T kafka1 "$@"; }

echo "Verificando conexion con los 3 brokers..."
k kafka-broker-api-versions --bootstrap-server "$BOOTSTRAP" | grep -E '^kafka[0-9]'

echo "Creando topico de carga (3 particiones, RF 3, retencion 24 h)..."
k kafka-topics --bootstrap-server "$BOOTSTRAP" --create --if-not-exists \
  --topic "$TOPIC" --partitions 3 --replication-factor 3
k kafka-configs --bootstrap-server "$BOOTSTRAP" --entity-type topics --entity-name "$TOPIC" \
  --alter --add-config "retention.ms=86400000,cleanup.policy=delete,min.insync.replicas=2"

echo ""
echo "========================================"
echo "PRUEBA A - Base: sin batching ni compresion"
echo "========================================"
k kafka-producer-perf-test --topic "$TOPIC" \
  --num-records "$REGISTROS" --record-size 300 --throughput -1 \
  --producer-props bootstrap.servers="$BOOTSTRAP" \
  acks=all batch.size=16384 linger.ms=0 compression.type=none

echo ""
echo "========================================"
echo "PRUEBA B - Configuracion de productos-service: batch 32 KB, linger 10 ms, lz4, idempotente"
echo "========================================"
k kafka-producer-perf-test --topic "$TOPIC" \
  --num-records "$REGISTROS" --record-size 300 --throughput -1 \
  --producer-props bootstrap.servers="$BOOTSTRAP" \
  acks=all enable.idempotence=true batch.size=32768 linger.ms=10 compression.type=lz4

echo ""
echo "========================================"
echo "PRUEBA C - Consumidor: lectura de todo el topico"
echo "========================================"
k kafka-consumer-perf-test --bootstrap-server "$BOOTSTRAP" --topic "$TOPIC" \
  --messages $((REGISTROS * 2)) --group "lab-carga-$(date +%s)" --timeout 60000

echo ""
echo "========================================"
echo "PRUEBAS FINALIZADAS"
echo "Comparar records/sec, MB/sec y latencias (avg, 99th) entre A y B."
echo "Kafka UI: http://<IP-EC2>:8090  (topico $TOPIC: mensajes repartidos en 3 particiones)"
echo "Limpiar:  curl -X DELETE .../api/kafka/topics/$TOPIC  o  docker compose exec kafka1 kafka-topics --bootstrap-server $BOOTSTRAP --delete --topic $TOPIC"
echo "========================================"
