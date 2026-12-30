# ClassMate Android

Native Android client and Node.js/MongoDB API for the ClassMate tuition-centre preview.

## Stack

- Android: Kotlin, Jetpack Compose, Retrofit, encrypted token storage.
- API: Node.js, Express, MongoDB, JWT.
- Local services: Docker Compose.

## Implemented foundation

- Jetpack Compose Android client with tutor, student, and parent sign-in roles.
- Tutor dashboard, class add/edit flow, searchable student directory with full add/edit profiles, attendance marking, and payment recording.
- Read-only family home, attendance, fees, and profile views.
- Express API with OTP sign-in, JWT authentication, role checks, request throttling, and tenant-scoped student, class, attendance, and payment endpoints.
- MongoDB collections and indexes for local development and deployment.

The current client is an MVP foundation. Fee dues and reminders, notices, multi-child parent switching, and onboarding are not implemented yet.

## Start the backend

1. Run `docker compose up --build` from this directory. MongoDB stores its data in the `classmate_mongo` Docker volume.
2. Insert fictional local sample accounts with `docker compose exec api npm run seed:dev`.
3. View the development OTP in the API log with `docker compose logs -f api`.

Docker Compose starts both API and MongoDB. MongoDB is mapped to host port `27017` for optional host-run development. Android emulator requests use `http://10.0.2.2:3000/` by default. Set `API_BASE_URL` in `local.properties` to change it.

Sample accounts use the phone numbers in `backend/src/seed-dev.js`; the six-digit sign-in code is printed in the API log. These accounts and names are fictional.

## Run backend tests

From `backend/`, run `npm install` once and then `npm test`. The integration tests start a temporary in-memory MongoDB and cover authentication, classes, student profiles, attendance, and payments.

## Android build

Open this directory in Android Studio and let Gradle sync. The project targets Android 8.0 (API 26) and uses a current Android Gradle Plugin/Kotlin toolchain. A local Android SDK is required to build or run it.

## Cloud and release notes

- Set `MONGODB_URI` to a managed MongoDB connection string and `MONGODB_DB` to the database name. Create a database user with only the required database permissions and restrict the database network access to the API host.
- Configure `OTP_PROVIDER_URL` and `OTP_PROVIDER_TOKEN` before production. The API POSTs `{ to, message }` to that authenticated HTTPS endpoint; development OTPs are printed by the server.
- Provision tutor/student/parent accounts through a trusted onboarding flow before enabling sign-in. `npm run seed:dev` refuses to run when `NODE_ENV=production`.
- Use HTTPS for the API and set a unique production `JWT_SECRET` with at least 32 characters.
- Keep real student records, MongoDB connection strings, and credentials out of source control.
- Database authorization is scoped through the authenticated tutor or linked student account.
- No API or database has been deployed. Configure an HTTPS API host, managed MongoDB, provider credentials, backups, and monitoring before real student data is used.
- A local Android SDK and Gradle toolchain are needed to build the APK. The GitHub Actions workflow builds a debug APK artifact from the repository.
