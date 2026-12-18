# Radar Fiscal MVP

Stack local de auditoría CFDI y consulta EFOS 69-B. Se despliega con una sola orden de Docker Compose. Compose ejecuta servicios separados para frontend, backend, PostgreSQL y Kafka; no se empaquetan varios procesos con estado en un único contenedor, lo que permite reiniciar y persistir cada servicio correctamente.

## Requisitos

- Docker Engine
- Docker Compose v2 (`docker compose`)
- Al menos 4 GB libres de RAM recomendados para construir imágenes y ejecutar el stack

## Arranque desde cero

Desde la raíz `radar-fiscal-java`:

```sh
cp .env.example .env
```

Edita `.env` y cambia `POSTGRES_PASSWORD`. Después construye y levanta todo:

```sh
docker compose up --build -d
```

En el primer arranque Compose:

1. Crea los volúmenes `pgdata` y `kafkadata` si todavía no existen.
2. Inicia PostgreSQL y Kafka en modo KRaft, sin Zookeeper.
3. Espera a que ambos pasen sus healthchecks y crea los tópicos del MVP.
4. Inicia Spring Boot. Flyway aplica las migraciones incluidas en `backend-java/src/main/resources/db/migration`; no se crean tablas manualmente.
5. Inicia Next.js en modo standalone y configura el proxy interno hacia el backend.

La aplicación queda en:

- Web: http://localhost:3000
- API y Actuator: http://localhost:8080
- PostgreSQL del host: `localhost:5432`
- Kafka para herramientas del host: `localhost:9092`

Dentro de la red de Compose el backend usa `db:5432` y `kafka:29092`. No cambies esas direcciones por `localhost` dentro de contenedores: `localhost` apuntaría al propio contenedor.

## Verificar

```sh
docker compose ps
```

Los servicios persistentes deben indicar `healthy`; `kafka-topics` es un inicializador de una sola ejecución y debe terminar con código `0`.

Comprobación de salud del backend:

```sh
curl -fsS http://localhost:8080/actuator/health
```

## Carga inicial 69-B

La importación no corre automáticamente en cada arranque. Dispara el job explícitamente:

```sh
curl -sS -X POST http://localhost:8080/api/v1/efos/imports/69b
```

El importador registra huella SHA-256 y metadatos HTTP (ETag/Last-Modified) para no reprocesar un lote idéntico. Repetir el POST es seguro: el servicio detecta una fuente sin cambios y no vuelve a insertar sus registros.

Consulta un RFC en el historial importado:

```sh
curl -fsS http://localhost:8080/api/v1/efos/rfc/KME210930DD2
```

Smoke test de tres pasos:

```sh
curl -fsS http://localhost:8080/actuator/health
curl -sS -X POST http://localhost:8080/api/v1/efos/imports/69b
curl -fsS http://localhost:8080/api/v1/efos/rfc/KME210930DD2
```

## Logs y detención

```sh
docker compose logs -f backend
```

Detener servicios conservando los datos:

```sh
docker compose down
```

Borrar también PostgreSQL y el estado de Kafka (operación destructiva):

```sh
docker compose down -v
```

`down -v` elimina permanentemente los volúmenes `pgdata` y `kafkadata`. Las imágenes y el código no se eliminan.

## Configuración

Los puertos se cambian en `.env`: `FRONTEND_PORT`, `BACKEND_PORT`, `POSTGRES_PORT` y `KAFKA_PORT`. Si cambias `KAFKA_PORT`, Compose anuncia ese puerto a clientes ejecutados en el host, mientras los servicios internos siguen usando `kafka:29092`.

Los datos se guardan en PostgreSQL con Flyway. Las tablas de auditoría se llaman `cfdi_audit_jobs` y `cfdi_audit_items`; las tablas EFOS/watchlist se crean con las migraciones versionadas. El endpoint de importación 69-B y los endpoints administrativos no tienen autenticación en este MVP: mantenlo en una red local confiable y no publiques estos puertos directamente a Internet.

## Reconstruir después de cambios

```sh
docker compose up --build -d
```

Verifica el estado y los logs si un servicio no queda saludable:

```sh
docker compose ps
docker compose logs --tail=200 backend frontend kafka
```

El build del backend compila el JAR dentro de una etapa Maven/Java 25; el runtime contiene solo JRE. El frontend usa `output: standalone` y ejecuta Node como usuario no-root. Ejecuta las pruebas del backend (`mvn clean verify`) y las validaciones del frontend (`npm run lint && npm run build`) antes de publicar imágenes.
