# reserva-citas-medicas

Aplicación full-stack para gestionar médicos, especialidades, pacientes, exámenes y consultas, con autenticación, reportes y un asistente de IA. Proyecto del curso Full-Stack de MitoCode.

| Carpeta | Contenido |
| --- | --- |
| `mediapp-backend/` | API REST: Java 25, Spring Boot 4.1, Spring AI, Maven |
| `mediapp-frontend/` | SPA: Angular 22 + Angular Material |
| `.agents/`, `mediapp-*/.agents/` | Specs, agentes y skills de IA |

## Requisitos

- JDK 25 (con `JAVA_HOME` configurado). Maven no hace falta: se usa el wrapper.
- Node.js 24 y npm 11
- PostgreSQL con la extensión `pgvector`, y un proyecto de [Supabase](https://supabase.com) para Auth y Storage (su PostgreSQL sirve como base de datos)
- Una API key de OpenAI
- El servidor MCP [medical-mcp](https://github.com/JamesANZ/medical-mcp), compilado localmente

## 1. Configurar las credenciales

```bash
cd mediapp-backend
cp .env.example .env
```

Completa `.env` con tus valores. Está en `.gitignore`: **no lo subas**. También puedes definir las mismas claves como variables de entorno.

| Variable | Uso |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Conexión JDBC a PostgreSQL |
| `SUPABASE_URL`, `SUPABASE_ANON_KEY` | Login con Supabase Auth |
| `SUPABASE_SERVICE_ROLE_KEY` | Subida de fotos y alta de usuarios (secreta) |
| `SUPABASE_BUCKET` | Bucket de fotos (por defecto `photos`) |
| `API_KEY` | OpenAI |

> **Importante: usa tus propias claves.** El repositorio no incluye credenciales y `.env.example` solo trae valores de ejemplo. Antes de arrancar el backend debes actualizar en `mediapp-backend/.env`:
>
> - **Base de datos:** `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`
> - **OpenAI:** `API_KEY`
> - **Supabase:** `SUPABASE_URL`, `SUPABASE_ANON_KEY` y `SUPABASE_SERVICE_ROLE_KEY`
>
> Si una clave se expone, genera otra en el panel del proveedor, revoca la anterior, actualiza `.env` y reinicia el backend.

### Servidores MCP

El backend necesita `medical-mcp` para arrancar:

```bash
git clone https://github.com/JamesANZ/medical-mcp.git
cd medical-mcp
npm install
npx tsc
```

Luego edita `mediapp-backend/src/main/resources/mcp/mcp-servers.json` con las rutas de tu máquina: `node`, `npx` y `medical-mcp/build/index.js`.

## 2. Configurar la base de datos

1. Habilita pgvector: `CREATE EXTENSION IF NOT EXISTS vector;`
2. En Supabase Storage, crea un bucket público llamado `photos`.
3. Arranca el backend una vez (paso 3): Hibernate crea las tablas (`ddl-auto: update`). El esquema de referencia está en [`schema-backup.sql`](mediapp-backend/.agents/features/dbentity/resources/sql_output/schema-backup.sql).
4. De [`data.sql`](.agents/features/security/resources/data.sql), ejecuta solo los `INSERT` de `Role`, `menu` y `menu_role`. Omite los de `user_data` y `user_role`: corresponden a usuarios de otro proyecto de Supabase.
5. Crea la función que usa el reporte de consultas:

   ```sql
   CREATE OR REPLACE FUNCTION fn_list()
   RETURNS TABLE (quantity integer, consultdate text)
   LANGUAGE sql AS $$
     SELECT count(*)::integer, to_char(c.consult_date, 'DD/MM/YYYY')
     FROM consult c
     GROUP BY to_char(c.consult_date, 'DD/MM/YYYY')
     ORDER BY min(c.consult_date);
   $$;
   ```

6. Crea tu usuario administrador (se registra en Supabase Auth y en la base de datos):

   ```bash
   curl -X POST http://localhost:8080/v1/admin/users \
     -H "Content-Type: application/json" \
     -d '{"idUser":1,"email":"admin@example.com","password":"cambia-esta-clave","roles":["ADMIN"]}'
   ```

> `/v1/admin/users` es público en este proyecto educativo. Restríngelo al rol ADMIN antes de desplegarlo.

## 3. Ejecutar el backend

```bash
cd mediapp-backend
./mvnw spring-boot:run        # Windows PowerShell: .\mvnw.cmd spring-boot:run
```

Queda en http://localhost:8080. Para compilar sin tests: `./mvnw clean package -DskipTests`. Tests: `./mvnw test` (`MediappBackendApplicationTests` necesita el `.env`, la base de datos y los servidores MCP).

## 4. Ejecutar el frontend

```bash
cd mediapp-frontend
npm ci
npm start
```

Abre http://localhost:4200. La URL del backend está en `src/environments/`. Compilar: `npm run build`. Tests: `npm test`.

## Estado de los tests

Ambos proyectos compilan y el test de arranque del backend pasa con el `.env` configurado. Problemas conocidos:

- **Backend:** los tests de controladores fallan porque su contexto no carga los beans de Spring Security y JDBC que se añadieron después.
- **Frontend:** 28 de 29 tests fallan en Vitest por una incompatibilidad al importar `ng2-pdf-viewer`.

## Specs y agentes de IA

El proyecto se desarrolló guiado por especificaciones con Claude Code:

- **Instrucciones:** `CLAUDE.md` en la raíz, el backend y el frontend.
- **Specs:** `.agents/features/<nombre>/spec/` en la raíz (full-stack), el backend y el frontend; y `mediapp-backend/openspec/` (OpenSpec).
- **Subagentes:** `.agents/subagents/` en cada nivel.
- **Skills:** `.agents/skills/` en el backend y el frontend.
- **Workflows y comandos:** `mediapp-backend/.agents/workflows/` y `mediapp-backend/.claude/`.
- **Prompts de la aplicación:** `mediapp-backend/src/main/resources/prompts/`.
