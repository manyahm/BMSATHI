# BMSathi — Deployment Guide

## 1. MySQL Database Hosting
Provision a MySQL 8.0 instance (Railway, Aiven, PlanetScale-compatible MySQL, AWS RDS, or Render-compatible managed MySQL).
Run the schema and base seed scripts once against your database:
1. `database/01_schema.sql`
2. `database/02_seed_base.sql`

## 2. Java Spring Boot Backend (`bmsathi-backend/`)
The backend requires **Java 21+** and Maven (`pom.xml` or included `Dockerfile`).
Deploy as a Docker web service or Java runtime service (e.g., Railway, Render Docker, Fly.io, AWS ECS/App Runner).

### Required Environment Variables
| Variable | Purpose |
| --- | --- |
| `PORT` | HTTP port (default `5000`) |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | MySQL host, port (`3306`), database (`bmsathi`) |
| `DB_USER`, `DB_PASSWORD` | MySQL credentials |
| `JWT_SECRET` | Random secret >= 32 characters |
| `ADMIN_INVITE_CODE` | Secret invite code required to register an admin account |
| `RESTRICT_BMSCE_DOMAIN` | `true` to enforce `@bmsce.ac.in` emails |
| `CORS_ORIGINS` | Comma-separated frontend URLs (e.g. `https://your-app.vercel.app`) |
| `BMSATHI_DATA_DIR` | Path containing Excel/JSON source files for import |
| `BMSATHI_AUTO_IMPORT` | `true` to seed empty tables on boot |
| `GEMINI_API_KEY` | Google Gemini API key (never expose to React!) |
| `GEMINI_MODEL` | Default `gemini-3.5-flash-lite` |

## 3. React Frontend (`client/`)
Deploy to Vercel, Netlify, or Cloudflare Pages:
- **Root directory**: `client`
- **Build command**: `npm run build`
- **Output directory**: `dist`
- Update `client/vercel.json` or configure `/api/*` rewrite to point to your deployed Spring Boot backend URL.

## 4. Security Notes
- Never commit `.env` files, MySQL passwords, JWT secrets, or `GEMINI_API_KEY`.
- Change `ADMIN_INVITE_CODE` and `JWT_SECRET` before public deployment.
