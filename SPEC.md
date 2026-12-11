# SPEC: Gestor de Solicitudes con Notificación

## 1. Modelo de Datos (`solicitudes`)
- `id`: Long (PK, autoincremental)
- `titulo`: String (obligatorio, max 100)
- `descripcion`: String (obligatorio)
- `email`: String (obligatorio, destinatario de notificación)
- `fechaCreacion`: LocalDateTime (automático)

## 2. Contrato de API (Backend)
- `GET /api/solicitudes` → `200 OK` | Lista todas las solicitudes.
- `POST /api/solicitudes` → `201 Created` | Guarda en PostgreSQL y dispara notificación al Worker.
- `DELETE /api/solicitudes/{id}` → `204 No Content` | Elimina una solicitud.

## 3. Contrato Serverless (Cloudflare Worker)
- `POST /` con header `X-Worker-Secret`
- Body: `{ "to": "correo", "subject": "asunto", "html": "contenido" }`
- Respuesta: `200 OK` si Resend acepta el envío; `401 Unauthorized` si falla el secreto.

## 4. Criterios de Aceptación
1. Crear una solicitud desde el frontend la persiste en Neon (PostgreSQL).
2. Al crearse, llega un correo de confirmación vía Cloudflare Worker + Resend.
3. Todos los servicios se despliegan mediante CLI.
