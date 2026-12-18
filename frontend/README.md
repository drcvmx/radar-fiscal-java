# Radar Fiscal Frontend

Interfaz web para auditoría CFDI y consultas de historial EFOS 69-B.

## Requisitos

- Node.js 20.9 o posterior
- Backend Spring Boot disponible en `http://localhost:8080`

## Desarrollo

```sh
npm install
npm run dev
```

Abre `http://localhost:3000`. El handler de Next reenvía `/backend/*` al backend para evitar CORS. En ejecución nativa usa `BACKEND_API_URL=http://localhost:8080`; dentro de Docker Compose se configura como `http://backend:8080`.

## Flujos disponibles

- Cargar un XML CFDI 3.3/4.0 de hasta 5 MB y consultar su UUID SAT.
- Recuperar el resultado persistido por ID de job.
- Cruce automático del RFC emisor con el historial EFOS local.
- Buscar RFC, importar la lista 69-B y agregar o quitar RFC de la watchlist.

La watchlist se persiste en PostgreSQL por RFC, con una restricción única global. No está separada por empresa ni usuario y no tiene autenticación en este MVP; los clientes del mismo backend comparten la misma lista. Altas repetidas reactivan la fila existente en lugar de crear duplicados. Al recargar, la interfaz vuelve a leer los RFC activos desde el backend.

La consulta CFDI por XML individual aún no cruza CFDI de pago relacionados. Para PPD, la presencia del complemento permanece indeterminada hasta cargar un conjunto de XML relacionado.