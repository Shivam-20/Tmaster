# ClassMate Android

Native Android client and Node.js/MongoDB API for the ClassMate tuition-centre preview.

## Stack

- Android: Kotlin, Jetpack Compose, Retrofit, encrypted token storage.
- API: Node.js, Express, MongoDB, JWT.
- Hosting: Neon Functions (Node.js 24) with MongoDB Atlas for the hosted preview; Docker Compose for local development.

## Implemented foundation

- Jetpack Compose Android client with tutor, student, and parent sign-in roles.
- Tutor dashboard, class add/edit flow, searchable student directory with full add/edit profiles, attendance marking, and payment recording.
- Read-only family home, attendance, fees, and profile views.
- Express API with username/password and OTP sign-in, scrypt password hashing, JWT authentication, role checks, request throttling, and tenant-scoped student, class, attendance, and payment endpoints.
- MongoDB collections and indexes for local development and deployment.

The current client is an MVP foundation. Fee dues and reminders, notices, multi-child parent switching, and onboarding are not implemented yet.

## Design

[ClassMate — Android UI Redesign (Penpot)](https://design.penpot.app/#/workspace?team-id=e7772416-37f3-8062-8009-28380f96cdad&file-id=48990264-9594-81a5-8009-2d54c37f90d1&page-id=48990264-9594-81a5-8009-2d54c37f90d2): 18 screen boards (C01–C18) on the Screens page, plus colour, type and component references on the Foundations page. Opening it requires access to the Penpot team.

## Start the backend

1. Run `docker compose up --build` from this directory. MongoDB stores its data in the `classmate_mongo` Docker volume.
2. Insert fictional local sample accounts with `docker compose exec api npm run seed:dev`.
3. View the development OTP in the API log with `docker compose logs -f api`.

Docker Compose starts both API and MongoDB. MongoDB is mapped to host port `27017` for optional host-run development. The hosted HTTPS API URL is embedded in `app/src/main/java/in/classmate/app/Api.kt`. To test against Docker Compose from an Android emulator, set `API_BASE_URL=http://10.0.2.2:3000/` in `local.properties` to override it.

Sample accounts use the credentials below. These accounts, names, and passwords are fictional and for development only.

| Role | Username | Password | Registered mobile |
| - | - | - | - |
| Tutor | `tutor` | `Tutor@1234` | `9000000000` |
| Student | `aarav` | `Aarav@1234` | `9000000011` |
| Parent | `neha` | `Neha@1234` | `9000000001` |

Use the Password tab on the Android sign-in screen, or `POST /api/v1/auth/login` with `{ "username", "password" }`. OTP sign-in still works in development; the six-digit code is printed in the API log.

## Hosted preview backend

The preview API is deployed as a Neon Function and backed by MongoDB Atlas:

- API base URL: `https://br-bitter-mud-bosdyohp-classmateapi.compute.c-11.us-east-2.aws.neon.tech/`
- Health check: `GET /health`
- MongoDB database: `classmate` with the fictional sample records and password accounts from `seed-dev.js`.

`backend/src/function.js` adapts the Express app to the Neon Functions `fetch` handler. Deploy an updated backend with the Neon CLI using `backend/src/function.js` as the source, setting `MONGODB_URI`, `MONGODB_DB`, `JWT_SECRET`, and OTP settings as function secrets.

> The preview currently runs with `NODE_ENV=development` and includes the sample password accounts above, while OTPs are written to the function logs instead of being sent by SMS. Replace the sample credentials, configure `OTP_PROVIDER_URL` and `OTP_PROVIDER_TOKEN`, switch `NODE_ENV` to `production`, tighten the Atlas IP access list, and enable backups before using real student data.

## Run backend tests

From `backend/`, run `npm install` once and then `npm test`. The integration tests start a temporary in-memory MongoDB and cover authentication, classes, student profiles, attendance, and payments.

## Android build

Open this directory in Android Studio and let Gradle sync. The project targets Android 8.0 (API 26) and uses a current Android Gradle Plugin/Kotlin toolchain. A local Android SDK is required to build or run it.

## Cloud and release notes

- Set `MONGODB_URI` to a managed MongoDB connection string and `MONGODB_DB` to the database name. Create a database user with only the required database permissions and restrict the database network access to the API host.
- Configure `OTP_PROVIDER_URL` and `OTP_PROVIDER_TOKEN` before production. The API POSTs `{ to, message }` to that authenticated HTTPS endpoint; development OTPs are printed by the server.
- Provision tutor/student/parent accounts through a trusted onboarding flow before enabling sign-in, and store passwords only as hashes (the API uses Node `scrypt`). `npm run seed:dev` refuses to run when `NODE_ENV=production`.
- Use HTTPS for the API and set a unique production `JWT_SECRET` with at least 32 characters.
- Keep real student records, MongoDB connection strings, and credentials out of source control.
- Database authorization is scoped through the authenticated tutor or linked student account.
- A preview API and Atlas database are deployed for development. OTP delivery, Atlas network restrictions, backups, and monitoring still need production hardening before real student data is used.
- A local Android SDK and Gradle toolchain are needed to build the APK. The GitHub Actions workflow builds a debug APK artifact from the repository.
