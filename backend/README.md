# CitizensConnect Backend (Spring Boot)

This folder contains a Spring Boot backend for the CitizensConnect frontend.

## Stack

- Spring Boot 3
- Spring Web
- Spring Data JPA
- Spring Validation
- Spring Security: BCrypt passwords, signed login tokens (JWT), a role check on every request
- H2 in-memory database

## Run

```bash
cd backend
mvn spring-boot:run
```

Server starts on `http://localhost:8080`.

## Health Check

```bash
curl http://localhost:8080/api/health
```

## Who may do what

Register, log in or sign in with Google to get a `token`, and send it as `Authorization: Bearer <token>`.

| Endpoint | Who |
| --- | --- |
| `GET /api/health`, `POST /api/auth/register`, `/login`, `/google` | everyone |
| `POST /api/auth/onboarding` | signed-in users |
| `POST /api/issues`, `GET /api/issues/mine`, `/map`, `POST /api/issues/{id}/upvote` | signed-in users |
| `GET /api/announcements`, `POST /api/feedback` | signed-in users |
| `GET /api/issues`, `PATCH /api/issues/{id}/status`, `POST /api/issues/{id}/responses`, `GET /api/feedback` | politicians, moderators, admin |
| `POST /api/announcements` | politicians, admin |
| `/api/admin/**` | admin |

## Settings

| Variable | Meaning |
| --- | --- |
| `APP_ADMIN_EMAIL` | the admin's email address |
| `APP_ADMIN_PASSWORD` | creates the admin account at the first start. Without it, the admin signs in with Google. |
| `JWT_SECRET` | signs the tokens, at least 32 characters. Without it, everyone signs in again after a restart. |
| `GOOGLE_CLIENT_ID` | the client ID for Google sign-in |
| `APP_CORS_ALLOWED_ORIGINS` | addresses of the website, separated by commas |

## Test

```bash
mvn verify
```

## Limits

The H2 database lives in memory, so all data is lost at a restart. For real use, add PostgreSQL.
