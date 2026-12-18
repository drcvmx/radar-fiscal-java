Plan corregido del backend (Radar Fiscal Preventivo)1. Base de Spring BootUbicación: backend-java/Stack: Java 25 LTS, Spring Boot 3.5.x, MavenDependencias: spring-boot-starter-web, spring-boot-starter-validation, spring-boot-starter-data-jpa, postgresql, flyway-core, spring-kafka, spring-boot-starter-actuatorEmpaquetado: JAR ejecutable y Dockerfile multietapa (build con Maven, runtime con JRE y límites explícitos de memoria JVM)2. Paquetes del monolito modularcom.radar.fiscal
├── shared
│   ├── api
│   ├── config
│   ├── persistence
│   └── outbox
├── efos
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── cfdi
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
└── alerts
    ├── api
    ├── application
    ├── domain
    └── infrastructure
Cada módulo mantiene sus entidades, repositorios, casos de uso y controladores aislados (sin repositorios globales ni joins cruzados que acoplen dominios).Alcance por fases: shared + efos cierran el MVP inicial; cfdi queda explícitamente en Fase 2 (con su migración V7__create_cfdi_audit_jobs.sql y V8__create_cfdi_audit_items.sql) para no dejar paquetes huérfanos.3. Migraciones Flyway (src/main/resources/db/migration/)V1__create_efos_batches.sql — lotes de importación (id UUID, source_url, etag, last_modified, fecha_corte, sha256, status, row_count, created_at)V2__create_efos_records.sql — filas históricas/transiciones (id UUID, batch_id, rfc, nombre, situacion, fecha_publicacion, fuente, record_hash, raw_json)V3__create_watchlist_rfcs.sql — RFCs vigilados por cliente/tenant (id UUID, rfc, activo, motivo, created_at)V4__create_outbox_events.sql — eventos transaccionales (id UUID, aggregate_type, aggregate_id, event_type, partition_key, payload_json, status, attempts, published_at, created_at)V5__create_processed_events.sql — control de idempotencia de consumidores Kafka (event_id PK, consumer_group, processed_at)(Fase 2) V6__create_audit_jobs.sql y V7__create_audit_items.sql — auditorías de lotes XML/ZIP y resultados por CFDI4. Modelado histórico 69-B (sin colisión por RFC)No usar rfc como clave única ni PRIMARY KEY.Calcular record_hash (SHA-256) sobre los campos normalizados de la fila/transición (rfc, situacion, oficio/fecha, fuente).Aplicar restricción única sobre (batch_id, record_hash) (o record_hash según política de snapshot) e índice no único en rfc para consultar el historial completo (incluyendo los 85 RFCs multi-fila detectados en el corte real).5. Importación 69-B (EfosImportService)Descargar el CSV desde SAT_69B_CSV_URL (o leer fixture local en pruebas).Leer ETag y Last-Modified como metadatos de trazabilidad, no como bloqueo ciego.Decodificar con charset configurable (CP1252 por defecto; fallback ISO-8859-1).Descartar las primeras skip-header-lines filas informativas (2 por defecto).Normalizar RFC, razón social y fechas; calcular sha256 del contenido normalizado.Si ya existe un lote con el mismo sha256, devolver SKIPPED sin reinsertar.Si es nuevo, persistir lote y registros en transacción y registrar EfosBatchImported en outbox_events dentro de la misma transacción.6. API inicial y trazabilidadGET /actuator/health (verificando DB)GET /api/v1/efos/rfc/{rfc}POST /api/v1/efos/imports/69bGET /api/v1/efos/imports/{batchId}POST /api/v1/watchlistDELETE /api/v1/watchlist/{rfc}Respuestas exitosas con { "status": "OK", "message": "...", "data": {} }; errores con ProblemDetail vía @RestControllerAdvice y correlationId / X-Request-Id en cabeceras y logs.7. Integración Kafka + OutboxTópicos: fiscal.efos.batch-imported, fiscal.cfdi.audit-requested, fiscal.alerts.triggered, fiscal.dlq.Relay / Poller: tarea programada (OUTBOX_POLL_MS) que toma eventos pendientes con bloqueo seguro (FOR UPDATE SKIP LOCKED o control atómico de estado), publica con partitionKey (rfc o batchId) y marca published_at.Consumidores: idempotentes vía processed_events, reintentos con backoff y envío a fiscal.dlq ante fallos no recuperables.8. Configuración y variables de entornoPerfiles: application.yml, application-local.yml, application-docker.yml (sin secretos en el repo).Variables clave: SPRING_DATASOURCE_URL, KAFKA_BOOTSTRAP_SERVERS, SAT_69B_CSV_URL, SAT_69B_CHARSET=CP1252, SAT_69B_SKIP_LINES=2, OUTBOX_POLL_MS=2000, KAFKA_RETRY_MAX_ATTEMPTS=3.9. PruebasUnitarias (JUnit 5 + Mockito): parser CP1252, RFCs multi-fila, SKIPPED por SHA-256 duplicado, reglas de EfosImportService.Web/API: MockMvc para controladores y ProblemDetail.Integración obligatoria: Flyway + repositorios sobre PostgreSQL con Testcontainers.Integración opcional (perfil integration): Kafka con Testcontainers.10. Contenedores (docker-compose.yml corregido)backend:
  build: ./backend-java
  ports:
    - "8080:8080"
  environment:
    SPRING_PROFILES_ACTIVE: docker
  depends_on:
    postgres:
      condition: service_healthy
    kafka:
      condition: service_healthy
11–12. Etapas y criterio de terminadoEjecutar en orden: esqueleto → Flyway/entidades → Actuator → importador 69-B → consulta/watchlist → Outbox/Kafka/DLQ → Docker/Compose → smoke test y bitácora.Listo cuando: Flyway crea el esquema, repetir la misma importación da SKIPPED sin duplicar historial, /actuator/health valida PostgreSQL, el relay publica EfosBatchImported a Kafka, el arranque respeta service_healthy en postgres y kafka, y GET /api/v1/efos/rfc/{rfc} responde con el historial.