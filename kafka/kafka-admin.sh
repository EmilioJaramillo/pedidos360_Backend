#!/usr/bin/env bash
# Operaciones de administracion de Kafka por CLI (equivalentes a kafka-admin-service).
# Uso desde la carpeta del proyecto:  ./kafka/kafka-admin.sh <comando> [args]
#   cluster                         brokers y controlador
#   topicos                         lista los topicos
#   describir <topico>              lider, replicas e ISR por particion + configuracion
#   retencion <topico> <ms>         cambia retention.ms
#   particiones <topico> <total>    aumenta el numero de particiones
#   grupos                          lista consumer groups
#   lag <grupo>                     offsets, log-end-offset y lag por particion
#   reset <grupo> <topico>          reinicia offsets al inicio (el grupo debe estar detenido)
set -euo pipefail

BOOTSTRAP="kafka1:29092,kafka2:29092,kafka3:29092"
k() { docker compose exec -T kafka1 "$@"; }

case "${1:-}" in
  cluster)     k kafka-broker-api-versions --bootstrap-server "$BOOTSTRAP" | grep -E '^kafka[0-9]' ;
               # Registro de brokers y controlador en Zookeeper
               k zookeeper-shell zookeeper1:2181 ls /brokers/ids 2>/dev/null | tail -1
               k zookeeper-shell zookeeper1:2181 get /controller 2>/dev/null | tail -1 ;;
  topicos)     k kafka-topics --bootstrap-server "$BOOTSTRAP" --list ;;
  describir)   k kafka-topics --bootstrap-server "$BOOTSTRAP" --describe --topic "$2"
               k kafka-configs --bootstrap-server "$BOOTSTRAP" --describe --entity-type topics --entity-name "$2" ;;
  retencion)   k kafka-configs --bootstrap-server "$BOOTSTRAP" --alter --entity-type topics \
                 --entity-name "$2" --add-config "retention.ms=$3" ;;
  particiones) k kafka-topics --bootstrap-server "$BOOTSTRAP" --alter --topic "$2" --partitions "$3" ;;
  grupos)      k kafka-consumer-groups --bootstrap-server "$BOOTSTRAP" --list ;;
  lag)         k kafka-consumer-groups --bootstrap-server "$BOOTSTRAP" --describe --group "$2" --members --verbose || true
               k kafka-consumer-groups --bootstrap-server "$BOOTSTRAP" --describe --group "$2" ;;
  reset)       k kafka-consumer-groups --bootstrap-server "$BOOTSTRAP" --group "$2" --topic "$3" \
                 --reset-offsets --to-earliest --execute ;;
  *)           sed -n '2,12p' "$0"; exit 1 ;;
esac
