# Gestor de Solicitudes con Notificación

Sistema web desarrollado bajo la metodología **Spec-Driven Development (SDD)** (ver [`SPEC.md`](./SPEC.md)), compuesto por un backend en **Spring Boot**, base de datos **PostgreSQL en Neon**, función serverless en **Cloudflare Workers** con **Resend** para notificaciones por correo electrónico y frontend estático desplegado en **Vercel**, todo provisionado y desplegado mediante **CLI**.

---

## Arquitectura y URLs en Producción

```text
Frontend (Vercel) ──▶ Backend Spring Boot (Railway) ──▶ PostgreSQL (Neon)
                              │
                              ▼ (POST + X-Worker-Secret)
                   Cloudflare Worker ──▶ Resend API (Email)
```

| Servicio | Plataforma | URL / Identificador |
| :--- | :--- | :--- |
| **Frontend** | Vercel | https://frontend-phi-flame-82.vercel.app |
| **Backend API** | Railway | https://backend-production-66497e30.up.railway.app/api/solicitudes |
| **Worker Serverless** | Cloudflare Workers | https://notificador-app.yesvelo00.workers.dev |
| **Base de Datos** | Neon PostgreSQL | Proyecto `gestor-solicitudes` (`neondb`) |

---

## Estructura del Proyecto

```text
.
├── SPEC.md                                     # Especificación SDD (modelos, contratos y criterios)
├── README.md                                   # Guía de despliegue por CLI
├── .gitignore
├── backend/
│   ├── Dockerfile                              # Build multi-stage Maven + Java 21 JRE
│   ├── .dockerignore
│   ├── pom.xml                                 # Spring Boot 3.3.5 (Web, Data JPA, PostgreSQL)
│   └── src/main/
│       ├── java/com/app/
│       │   ├── AppApplication.java             # Punto de entrada Spring Boot
│       │   ├── Solicitud.java                  # Entidad JPA (tabla solicitudes)
│       │   ├── SolicitudRepository.java        # Repositorio JpaRepository
│       │   └── SolicitudController.java        # Único Controller REST (/api/solicitudes)
│       └── resources/
│           └── application.properties          # Configuración mediante variables de entorno
├── worker/
│   ├── wrangler.toml                           # Configuración del Worker notificador-app
│   └── src/index.js                            # Validación X-Worker-Secret y envío vía Resend
└── frontend/
    └── index.html                              # Interfaz web conectada a API_URL
```

---

## Requisitos Previos

- **Node.js 18+** y **npm**
- **Java 21** y **Maven 3.9+** *(para compilación/pruebas locales; Railway construye con Docker)*
- Cuentas gratuitas en: **Neon**, **Resend**, **Cloudflare**, **Railway** y **Vercel**

---

## Guía de Despliegue Completo por CLI

> **Nota sobre Resend (plan gratuito):** Sin un dominio propio verificado, Resend solo permite enviar correos a la dirección con la que se creó la cuenta. Configura `OVERRIDE_EMAIL_TO` con ese correo autorizado para las pruebas.

### Paso 1: Base de Datos PostgreSQL con Neon CLI

1. Instalar la CLI de Neon e iniciar sesión:
   ```bash
   npm install -g neon@latest
   neon auth
   ```
2. Listar proyectos o crear uno nuevo:
   ```bash
   neon projects list
   # Si aún no existe:
   neon projects create --name gestor-solicitudes
   ```
3. Obtener los datos de conexión (host, usuario, contraseña y base `neondb`):
   ```bash
   neon connection-string --project-id <PROJECT_ID> --extended
   ```
   Con esos datos arma tu `DATABASE_URL` JDBC:
   ```text
   jdbc:postgresql://<HOST>/neondb?sslmode=require
   ```

---

### Paso 2: Función Serverless con Cloudflare Wrangler CLI

1. Ingresar a la carpeta `worker/` e iniciar sesión en Cloudflare:
   ```bash
   cd worker
   npx wrangler login
   ```
   *(Si es la primera vez usando Workers, asegúrate de tener registrado tu subdominio `*.workers.dev` en el dashboard de Cloudflare).*

2. Desplegar el Worker y anotar la URL generada (`https://notificador-app.<subdominio>.workers.dev`):
   ```bash
   npx wrangler deploy
   ```

3. Configurar los secretos del Worker:
   ```bash
   npx wrangler secret put WORKER_SECRET_KEY
   npx wrangler secret put RESEND_API_KEY
   npx wrangler secret put OVERRIDE_EMAIL_TO
   ```

4. Verificar el Worker (`401 Unauthorized` sin secreto, `200 OK` con secreto válido):
   ```bash
   curl -X POST https://notificador-app.<subdominio>.workers.dev \
     -H "Content-Type: application/json" \
     -H "X-Worker-Secret: <TU_WORKER_SECRET_KEY>" \
     -d '{"to":"correo@ejemplo.com","subject":"Prueba Worker","html":"<p>Operativo</p>"}'
   ```

---

### Paso 3: Backend Spring Boot con Railway CLI

1. Instalar Railway CLI e iniciar sesión:
   ```bash
   npm install -g @railway/cli
   railway login
   ```

2. Inicializar el proyecto y crear el servicio dentro de `backend/`:
   ```bash
   cd ../backend
   railway init --name gestor-solicitudes
   railway add --service backend
   ```

3. Cargar las variables de entorno del servicio:
   ```bash
   railway variable set --service backend --skip-deploys \
     "DATABASE_URL=jdbc:postgresql://<HOST>/neondb?sslmode=require" \
     "DB_USER=<TU_DB_USER>" \
     "DB_PASS=<TU_DB_PASS>" \
     "WORKER_URL=https://notificador-app.<subdominio>.workers.dev" \
     "WORKER_SECRET_KEY=<TU_WORKER_SECRET_KEY>"
   ```

4. Generar el dominio público del backend y desplegar el contenedor Docker:
   ```bash
   railway domain --service backend --port 8080
   railway up --service backend --ci
   ```

5. Consultar logs si deseas confirmar el arranque de Spring Boot y la conexión a Neon:
   ```bash
   railway logs --service backend --lines 40
   ```

---

### Paso 4: Frontend con Vercel CLI

1. Actualizar la constante `API_URL` en `frontend/index.html` con el dominio público generado por Railway:
   ```javascript
   const API_URL = "https://<TU-BACKEND>.up.railway.app/api/solicitudes";
   ```

2. Instalar Vercel CLI, iniciar sesión y desplegar a producción:
   ```bash
   npm install -g vercel
   cd ../frontend
   vercel login
   vercel --prod --yes
   ```

---

## Resumen de Variables de Entorno

| Variable | Servicio | Propósito |
| :--- | :--- | :--- |
| `DATABASE_URL` | Backend (Railway) | URL JDBC de PostgreSQL en Neon (`jdbc:postgresql://...`). |
| `DB_USER`, `DB_PASS` | Backend (Railway) | Credenciales de conexión a Neon PostgreSQL. |
| `WORKER_URL` | Backend (Railway) | URL pública del Cloudflare Worker notificador. |
| `WORKER_SECRET_KEY` | Backend y Worker | Clave compartida enviada en el header `X-Worker-Secret`. |
| `RESEND_API_KEY` | Cloudflare Worker | API Key privada para consumir la API REST de Resend. |
| `OVERRIDE_EMAIL_TO` | Cloudflare Worker | Correo autorizado en Resend para recibir las pruebas. |

---

## Verificación End-to-End

1. Abrir la URL pública del frontend en Vercel.
2. Registrar una solicitud ingresando **Título**, **Correo para notificación** y **Descripción**.
3. Confirmar que:
   - La solicitud aparece listada tras recargar la página (persistencia en **Neon PostgreSQL**).
   - Llega el correo de confirmación a través del **Cloudflare Worker + Resend**.
   - El botón **Eliminar** remueve el registro (`DELETE /api/solicitudes/{id}` → `204 No Content`).
