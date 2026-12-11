# Sertipiko: A Seminar Attendance and E-Certificate Management System

Web system for CIT-U that records seminar attendance with personal QR codes and issues
e-certificates only to participants whose attendance is verified. Anyone can verify a
certificate by its code.

| Folder | Stack | Details |
|---|---|---|
| [`backend/`](backend/README.md) | Spring Boot 3.5, Java 17, PostgreSQL (Supabase), Flyway | API, security, certificates, Brevo email, Google Drive |
| [`frontend/`](frontend/README.md) | React 19 + Vite | Participant, Organizer, and Administrator pages |
| [`docs/`](docs/) | PDF | Project development and hardening reports |

## Run locally

```bash
# 1. Backend (http://localhost:8080)
cd backend
cp .env.example .env          # fill in DB_URL, DB_USERNAME, DB_PASSWORD, ADMIN_*, optional API keys
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run

# 2. Frontend (http://localhost:5173)
cd frontend
cp .env.example .env
npm install
npm run dev
```

Database tables are created and updated automatically by Flyway on startup.
Secrets (database password, Brevo key, Google OAuth secret, reCAPTCHA secret) live only in
`backend/.env`, which is gitignored. The React app never receives an API key.

## Run the backend tests

```bash
cd backend
./mvnw test                   # Windows: mvnw.cmd test
```

No database or API keys are needed: the tests use an in-memory H2 database and mock the
external services. Expected result: `Tests run: 32, Failures: 0, Errors: 0` and
`BUILD SUCCESS`. See [backend/README.md](backend/README.md#running-the-backend-tests) for
what each test class covers.

## Branches

- `main`: stable releases only (merged from `develop` by pull request).
- `develop`: integration branch.
- Work branches from `develop`: `feature/*`, `fix/<issue>`, `hardening/<area>`, `test/<area>`,
  merged into `develop` by pull request.
