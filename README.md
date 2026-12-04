# Pedidos360 / Suspel Backend

Backend de Pedidos360 compuesto por cuatro microservicios Spring Boot 3.5 (Java 17), un clúster RabbitMQ de dos nodos y un clúster Apache Kafka de tres brokers. Todos los servicios validan el access token JWT emitido por Amazon Cognito y exigen el scope `suspel-api/productos-access`.

RabbitMQ resuelve el trabajo puntual (auditoría, notificaciones, fichas, emergencias). Kafka agrega el **streaming de movimientos de inventario**: un log replicado y reprocesable que alimenta métricas, alertas y el estado de stock por bodega. Si Kafka falla, `productos-service` solo lo registra en el log: el CRUD y RabbitMQ siguen funcionando.

| Servicio | Puerto | Rol |
|---|---|---|
| `productos-service` | 8080 | CRUD de productos Suspel (`/api/productos`). Publica eventos en RabbitMQ y en Kafka. |
| `procesador-service` | 8081 | Consumidores RabbitMQ (auditoría, notificaciones, documentos) y consumidores Kafka (métricas, alertas, estado). |
| `rabbit-admin-service` | 8082 | API REST para administrar colas, exchanges y bindings (`/api/admin`). |
| `kafka-admin-service` | 8083 | API REST para administrar tópicos, configuraciones y consumer groups (`/api/kafka`). |
| `rabbit1`, `rabbit2` | 5672/15672, 5673/15673 | Clúster RabbitMQ (management UI en 15672 y 15673). |
| `zookeeper1..3` | interno 2181 | Ensemble ZooKeeper de 3 nodos (quórum 2). |
| `kafka1..3` | 9092, 9093, 9094 (solo localhost) | Brokers Kafka (Confluent 7.5.0), red interna `kafkaN:29092`. |
| `kafka-ui` | 8090 | Kafka UI (provectuslabs) con login. |

## Mensajería

| Exchange | Tipo | Routing key | Cola | DLQ |
|---|---|---|---|---|
| `suspel.inventario.topic` | topic | `producto.#` | `q.auditoria` | `q.auditoria.dlq` |
| `suspel.operaciones.direct` | direct | `stock.bajo` | `q.notificaciones` | `q.notificaciones.dlq` |
| `suspel.operaciones.direct` | direct | `documento.ficha` | `q.documentos` | `q.documentos.dlq` |
| `suspel.emergencias.topic` | topic | `emergencia.#` | `q.emergencias` (prioridad 0-10) | `q.emergencias.dlq` |

Las DLQ reciben los mensajes rechazados a través del exchange `suspel.dlx` (direct). Los nombres se definen en el `application.yml` de cada servicio, bajo `suspel.rabbit`.

Confirmación de mensajes en `procesador-service` (`acknowledge-mode: manual`, clase `ManejadorMensajes`):

| Resultado | Acción |
|---|---|
| Procesado correctamente | `basicAck` |
| JSON inválido, campos faltantes o clase IMO desconocida | `basicNack(requeue=false)` → DLQ |
| Error recuperable (canal de notificaciones o BD no disponible) | Se republica con `x-intentos + 1`; al superar `max-intentos` (3) → DLQ |
| Error no controlado | `basicNack(requeue=false)` → DLQ |

Cada envío a DLQ queda registrado en el log con la cola, el `message_id` y el motivo. Para simular un error recuperable: `CANAL_NOTIFICACIONES=false`.

## Streaming con Kafka

### Clúster

`docker-compose.kafka.yml` levanta 3 ZooKeeper y 3 brokers con estos valores por defecto: `default.replication.factor=3`, `min.insync.replicas=2`, `num.partitions=3`, `auto.create.topics.enable=false` y `unclean.leader.election.enable=false`. Con RF 3 y min ISR 2, el clúster acepta escrituras con un broker caído sin perder mensajes confirmados. El contenedor `kafka-init` ejecuta `kafka/crear-y-verificar-topics.sh` antes de que arranquen los servicios. `productos-service` declara los mismos tópicos como beans `NewTopic`.

### Tópicos

| Tópico | Particiones / RF | cleanup.policy | Retención | Contenido |
|---|---|---|---|---|
| `suspel.inventario.movimientos` | 3 / 3 | `delete` | 7 días | Un evento por cambio: tipo, cantidad anterior, nueva y variación |
| `suspel.inventario.estado` | 3 / 3 | `compact` | Último valor por clave | Snapshot del stock de cada producto; tombstone (`null`) al eliminar |
| `*.DLT` (uno por tópico) | 3 / 3 | `delete` | 30 días | Mensajes que fallaron tras los reintentos |

La clave de todos los mensajes es el `productoId`. Así, los eventos de un producto caen siempre en la misma partición y se procesan en orden. Por esa misma razón, la API de administración no permite cambiar las particiones de los tópicos `suspel.*`.

### Productor (`productos-service`)

`KafkaStreamingPublisher` envía DTOs tipados (`MovimientoInventarioEvento`, `EstadoStockEvento`) con `JsonSerializer`. La configuración del productor es `acks=all`, idempotente, `lz4`, `linger.ms=10`, `batch.size=32768` y `max.block.ms=5000`. El envío es asíncrono: el resultado (partición/offset o error) solo se registra en el log y nunca interrumpe la operación REST.

### Consumer groups (`procesador-service`)

| Grupo | Tópico | Responsabilidad | Endpoint |
|---|---|---|---|
| `procesador-metricas` | movimientos | Totales por tipo y bodega, unidades retiradas, idempotente por `eventoId` | `GET /api/actividad/streaming/metricas` |
| `procesador-alertas` | movimientos | Reglas: `STOCK_CRITICO` (< 100), `CAIDA_BRUSCA` (≥ 50 %), `BAJA_CON_STOCK` | `GET /api/actividad/streaming/alertas` |
| `procesador-estado` | estado (compactado) | Reconstruye el stock por bodega leyendo desde el inicio en cada arranque | `GET /api/actividad/streaming/estado` |

- **División de responsabilidades:** `metricas` y `alertas` leen el mismo tópico con grupos distintos, así que cada grupo recibe todos los mensajes (fan-out).
- **Balanceo de carga:** cada listener corre con `concurrency: 3` (3 consumidores, 1 partición cada uno) y usa `CooperativeStickyAssignor`. Una segunda instancia del servicio reparte las particiones sin detener el grupo.

Los listeners (`@KafkaListener`) solo deserializan y delegan; la lógica vive en servicios separados.

### Manejo de errores

| Situación | Tratamiento |
|---|---|
| JSON ilegible | `ErrorHandlingDeserializer` → sin reintentos → `.DLT` |
| Payload inválido (`validar()` → `EventoInvalidoException`) | No reintentable → `.DLT` |
| Error recuperable (p. ej. `CANAL_ALERTAS=false`) | 3 reintentos cada 1 s (`DefaultErrorHandler` + `FixedBackOff`) → `.DLT` |
| Relectura de un evento ya procesado | Se omite (idempotencia por `eventoId`) |

Cada intento y cada envío a la DLT quedan en el log con el tópico, la partición, el offset, la clave y la causa. El mensaje va a la DLT en la misma partición del original, con cabeceras `kafka_dlt-*`.

### Administración

`kafka-admin-service` usa el `AdminClient` de Kafka:

| Método | Ruta | Uso |
|---|---|---|
| GET | `/api/kafka/cluster` | Brokers vivos y controller |
| GET, POST | `/api/kafka/topics` | Listar (con particiones subreplicadas) / crear |
| GET, DELETE | `/api/kafka/topics/{nombre}` | Detalle (líder, réplicas, ISR, offsets, configs) / eliminar |
| PATCH | `/api/kafka/topics/{nombre}/retention` | `{"retentionMs": 86400000}` |
| PATCH | `/api/kafka/topics/{nombre}/config` | `{"configs": {"segment.ms": "3600000"}}` |
| PATCH | `/api/kafka/topics/{nombre}/partitions` | `{"total": 6}` (solo aumentar) |
| GET | `/api/kafka/consumer-groups` | Grupos con estado, miembros y lag total |
| GET, DELETE | `/api/kafka/consumer-groups/{id}` | Miembros, asignación, offsets y lag por partición / eliminar |
| POST | `/api/kafka/consumer-groups/{id}/reset-offsets` | `{"topico": "...", "estrategia": "earliest"}` (con el grupo detenido) |

```json
POST /api/kafka/topics {"nombre": "lab-reportes", "particiones": 3, "replicas": 3, "retentionMs": 86400000, "cleanupPolicy": "delete"}
```

Reglas:

- `replicas` no puede superar los brokers vivos.
- `min.insync.replicas` se ajusta a `RF - 1`.
- Los tópicos `suspel.*` y `__*` no se eliminan ni cambian particiones o `cleanup.policy`.

Respuestas: `400` datos inválidos, `404` no existe, `409` ya existe, es del sistema o el grupo está activo, `503` Kafka no responde.

### Scripts

| Script | Uso |
|---|---|
| `kafka/crear-y-verificar-topics.sh` | Crea y configura los 4 tópicos (lo ejecuta `kafka-init`; es idempotente) |
| `kafka/kafka-admin.sh` | `cluster`, `topicos`, `describir`, `retencion`, `particiones`, `grupos`, `lag`, `reset` por CLI |
| `kafka/prueba-carga.sh` | `kafka-producer-perf-test` A/B (base vs. configuración del servicio) + `kafka-consumer-perf-test` |

## Ejecutar

Requisitos: Docker con Compose y Java 17 o superior. Se recomiendan 8 GB de RAM (t3.large) para todo el stack.

```bash
cp .env.example .env          # credenciales RabbitMQ y Kafka UI; COMPOSE_FILE une los 3 compose
docker compose up -d --build  # RabbitMQ + ZooKeeper x3 + Kafka x3 + Kafka UI + 4 microservicios
docker compose ps             # kafka-init debe quedar "Exited (0)"
```

Solo los brokers (para ejecutar los servicios desde el IDE; escuchan en `localhost:9092-9094`):

```bash
docker compose up -d rabbit1 rabbit2 kafka-init
cd productos-service && ./mvnw spring-boot:run
```

Verificar los clústeres:

```bash
docker compose exec rabbit1 rabbitmqctl cluster_status
./kafka/kafka-admin.sh cluster
./kafka/kafka-admin.sh describir suspel.inventario.movimientos
./kafka/kafka-admin.sh lag procesador-alertas
```

## Configuración común

| Propiedad / variable | Uso |
|---|---|
| `RABBIT_ADDRESSES` | Nodos del clúster (por defecto `localhost:5672,localhost:5673`) |
| `RABBIT_USER`, `RABBIT_PASS` | Credenciales de RabbitMQ |
| `KAFKA_BOOTSTRAP_SERVERS` | Brokers Kafka (por defecto `localhost:9092,localhost:9093,localhost:9094`; en Compose `kafkaN:29092`) |
| `KAFKA_UI_USER`, `KAFKA_UI_PASS` | Login de Kafka UI |
| `CANAL_ALERTAS` | `false` simula la caída del canal de alertas (reintentos → DLT) |
| `spring.security.oauth2.resourceserver.jwt.issuer-uri` | Issuer del User Pool de Cognito |
| `suspel.security.scope` | Scope exigido por la API |
| `suspel.cors.allowed-origins` | Orígenes permitidos (frontend Angular) |

Base de datos: H2 en memoria en `productos-service` (datos iniciales en `data.sql`) y en `procesador-service`.

## Despliegue en EC2

La instancia (t3.large recomendada; con t3.medium agregar 4 GB de swap) necesita Docker y Git. El Security Group debe abrir 8080-8083 para API Gateway y, solo para la IP del administrador, 15672, 15673 y 8090 (Kafka UI). Los puertos 9092-9094 de Kafka quedan ligados a `127.0.0.1` y no se exponen.

En API Gateway se agrega la ruta `ANY /api/kafka/{proxy+}` → `http://<IP-EC2>:8083/api/kafka/{proxy}` con el authorizer de Cognito. Los endpoints de streaming ya quedan cubiertos por `/api/actividad/{proxy+}`.

```bash
git clone https://github.com/EmilioJaramillo/pedidos360_Backend.git
cd pedidos360_Backend
cp .env.example .env && nano .env
docker compose up -d --build
docker compose ps
```

## Endpoints

| Servicio | Método | Ruta |
|---|---|---|
| productos-service | GET, POST | `/api/productos` |
| productos-service | GET, PUT, DELETE | `/api/productos/{id}` |
| productos-service | POST | `/api/emergencias` |
| procesador-service | GET | `/api/actividad/auditoria` |
| procesador-service | GET | `/api/actividad/notificaciones` |
| procesador-service | GET | `/api/actividad/fichas` |
| procesador-service | GET | `/api/actividad/emergencias` |
| procesador-service | GET | `/api/actividad/streaming/metricas`, `/alertas`, `/estado` |
| kafka-admin-service | ver [Administración](#administración) | `/api/kafka/...` |
| rabbit-admin-service | GET, POST | `/api/admin/queues` |
| rabbit-admin-service | GET, DELETE | `/api/admin/queues/{nombre}` |
| rabbit-admin-service | DELETE | `/api/admin/queues/{nombre}/messages` (purga) |
| rabbit-admin-service | GET, POST | `/api/admin/exchanges` |
| rabbit-admin-service | DELETE | `/api/admin/exchanges/{nombre}` |
| rabbit-admin-service | GET, POST | `/api/admin/bindings` |
| rabbit-admin-service | DELETE | `/api/admin/bindings?exchange=&cola=&routingKey=` |

Ejemplos de `rabbit-admin-service`:

```json
POST /api/admin/queues     {"nombre": "q.reportes", "conDlq": true, "ttlMs": 60000}
POST /api/admin/exchanges  {"nombre": "suspel.reportes.topic", "tipo": "TOPIC"}
POST /api/admin/bindings   {"exchange": "suspel.reportes.topic", "cola": "q.reportes", "routingKey": "reporte.#"}
```

Respuestas: `201` creado, `204` eliminado, `400` datos inválidos (con detalle por campo), `404` no existe, `409` ya existe o es un recurso del sistema (`suspel.rabbit-admin.recursos-protegidos`), `503` RabbitMQ no disponible.

## Avisos de emergencia

`POST /api/emergencias {"bodega": "Bodega 5", "tipo": "INCENDIO", "detalle": "..."}` publica en `suspel.emergencias.topic` un aviso con las sustancias de la bodega. La cola `q.emergencias` tiene `x-max-priority: 10`: un incendio (9) se despacha antes que una fuga de gas (7) o un derrame (5) aunque haya llegado después. `procesador-service` registra el aviso con folio `EM-000001` y lo deja en el log como despacho a Bomberos (simulado). Si RabbitMQ no recibe el aviso, la API responde `503` en lugar de perderlo en silencio.
