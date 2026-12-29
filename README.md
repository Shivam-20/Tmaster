# ClassMate Android

Native Android client and Node.js/MySQL API for the ClassMate tuition-centre preview.

## Stack

- Android: Kotlin, Jetpack Compose, Retrofit, encrypted token storage.
- API: Node.js, Express, MySQL, JWT.
- Local services: Docker Compose.

## Implemented foundation

- Jetpack Compose Android client with tutor, student, and parent sign-in roles.
- Tutor dashboard, student directory and add flow, attendance marking, and payment recording.
- Read-only family home, attendance, and payment views.
- Express API with OTP sign-in, JWT authentication, role checks, request throttling, and tenant-scoped student, class, attendance, and payment endpoints.
- MySQL schema and Docker Compose services for local development.

The current client is an MVP foundation. Class editing, student profile fields, fee dues and reminders, notices, multi-child parent switching, and onboarding are not implemented yet.

## Start the backend

1. Run `docker compose up --build` from this directory (MySQL initializes `backend/schema.sql` on its first start).
2. For local sample accounts, run `docker compose exec -T mysql mysql -uroot -plocal_root_only classmate < backend/dev-seed.sql` once.
3. View the development OTP in the API log with `docker compose logs -f api`.

Docker Compose starts both API and MySQL. The MySQL database is mapped to host port `3307` for optional host-run development. Android emulator requests use `http://10.0.2.2:3000/` by default. Set `API_BASE_URL` in `local.properties` to change it.

Sample accounts use the phone numbers in `backend/dev-seed.sql`; the six-digit sign-in code is printed in the API log. These accounts and names are fictional.

## Android build

Open this directory in Android Studio and let Gradle sync. The project targets Android 8.0 (API 26) and uses a current Android Gradle Plugin/Kotlin toolchain. A local Android SDK is required to build or run it.

## Cloud and release notes

- Configure `OTP_PROVIDER_URL` and `OTP_PROVIDER_TOKEN` before production. The API POSTs `{ to, message }` to that authenticated HTTPS endpoint; development OTPs are printed by the server.
- Provision tutor/student/parent accounts through a trusted onboarding flow before enabling sign-in.
- Use HTTPS for any deployed API and set a unique production JWT secret.
- The Compose JWT fallback is development-only; always provide a unique `JWT_SECRET` for a shared deployment.
- Set `DB_SSL_CA` to the database provider's CA file for a remote MySQL deployment. Use a shared rate-limit store or gateway when running multiple API instances.
- Keep real student records and credentials out of source control.
- Database authorization is scoped through the authenticated tutor or linked student account.
- This is a cloud-ready starter; no API or database has been deployed. Configure an HTTPS API host, managed MySQL, provider credentials, backups, and monitoring before real student data is used.
- A local Android SDK and Gradle toolchain are needed to build the APK. This source package was not built in this workspace.
