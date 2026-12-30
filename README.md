# KineZen

A gym consistency and accountability app for a small group of friends. You log workouts and meals, your band's steps and cardio sync in through Health Connect, and the group sees each other's activity in a shared feed with a weekly leaderboard. The push is social proof and well-timed reminders, not points or badges.

Android only for now. Shared with friends as a signed APK through [GitHub Releases](https://github.com/Prasanna-Gupta/Lift-Log/releases), and the app tells people when a newer build is out.

## Screenshots

<!-- Add the four files to docs/screenshots/ under these names, and replace the demo video line with a link. -->

| Home | Log workout | Progress | Diet |
| --- | --- | --- | --- |
| ![Home feed](docs/screenshots/home.png) | ![Log workout](docs/screenshots/log-workout.png) | ![Progress](docs/screenshots/progress.png) | ![Diet](docs/screenshots/diet.png) |

**Demo video:** link to come

## Features

- **Sign-in and onboarding:** Google sign-in (browser flow), then weight and height rulers, date of birth, activity level and goal. Calorie and macro targets come from Mifflin-St Jeor.
- **Workout logging:** editable day cards, an 873-exercise library with muscle and equipment filters, set/kg/reps entry, templates, and drafts that survive restarts. Saving the same day again updates it instead of duplicating it.
- **Diet logging:** food search (a local food table first, then USDA FoodData Central through the backend), portion stepper, swipe to delete, a calorie ring and macro tiles. Calories burned from the band are shown beside what you've eaten. They aren't added to the target, which already allows for your activity level.
- **Home feed:** the group's last 3 days, grouped by person: workouts, meals, band workouts (treadmill, cycling and so on) and daily steps. A "trained today" row and a weekly leaderboard sit on top. Each kind of activity has its own privacy switch.
- **Health Connect:** reads exercise sessions, steps and calories on app open, on demand from Profile, and every 15 minutes in the background on Android 14+.
- **Progress:** personal records with estimated 1RM, weekly volume or sets per muscle group, a body-weight trend chart, and private progress photos.
- **Streaks:** kept by Postgres triggers on the first logged set of a day, with a one-day grace rule.
- **Notifications:** workout and meal reminders at times you choose, quiet hours, per-type switches, friend activity and leaderboard changes. Tapping one opens the right screen, and there's an in-app inbox.
- **Profile:** stats, a streak heatmap, editable details and privacy switches.
- **Self-update:** on launch the app checks the latest GitHub release and offers a download when it's newer.

## Stack

| Part | Technology |
| --- | --- |
| App | Kotlin Multiplatform + Compose Multiplatform (Android target shipped), ViewModels per screen |
| Data and auth | Supabase: Postgres with row-level security on every table, Auth (Google OAuth), Storage for progress photos |
| Backend | Node.js + Fastify on Render. Only a USDA food proxy and the notification checks |
| Push | Firebase Cloud Messaging (data-only messages drawn by the app) |
| Scheduling | `pg_cron` + `pg_net` calling the backend hourly (see [docs/nudge-scheduling.md](docs/nudge-scheduling.md)) |
| Health data | Android Health Connect |

## Repository layout

```
├── backend/                Fastify server: /food/* proxy, /internal/run-checks, notification rules and copy
│   └── test/               node --test suites
├── supabase/
│   ├── migrations/         0001 baseline … 0015, applied in filename order
│   └── tests/              SQL suites run against a throwaway Postgres
├── scripts/                test_db.sh (build a DB from migrations and run the suites), dump_schema.sh
├── docs/                   Runbooks
└── mobile/
    ├── version.properties  The app version (single source)
    ├── androidApp/         Android entry point, manifest, icons, R8 rules
    └── shared/src/
        ├── commonMain/     All UI and logic, one package per feature:
        │                   core, ui, auth, onboarding, feed, workout, diet, progress, profile, notifications
        ├── commonTest/     Unit and ViewModel tests
        ├── androidMain/    Android actuals: Health Connect, FCM, notifications, storage
        └── iosMain/        Partial (see Known limitations)
```

## Building and releasing

```bash
cd mobile
./gradlew :androidApp:assembleDebug :shared:testAndroidHostTest   # build + unit tests
./gradlew :androidApp:installRelease                              # judge performance on this, not debug
```

Release builds use R8 and baseline profiles. They're signed with the upload key named in `mobile/keystore.properties`, which is git-ignored (copy `keystore.properties.example`). Without that file they fall back to the debug key. Keep the `.jks` outside the repo and back it up: every update has to be signed with it.

To ship a new version:

1. Bump `versionName` in `mobile/version.properties`. `versionCode` is derived from it (1.2.3 becomes 10203).
2. Run `./gradlew :androidApp:assembleRelease`.
3. Publish a GitHub release tagged `v<versionName>` with `androidApp/build/outputs/apk/release/androidApp-release.apk` attached, not marked as a pre-release.

Installed apps older than the latest release then show an "Update available" card.

Database changes ship as numbered files in `supabase/migrations/`. Run a new one in the Supabase SQL editor **before** installing the build that needs it.

## Testing and CI

| Job | What it runs |
| --- | --- |
| Migrations and SQL tests | Builds a database from every migration on Postgres 17, then runs the 16 suites in `supabase/tests/` (streaks, feed and cardio/steps visibility, RLS and grants, notification prefs, device tokens, workout RPCs, …) |
| Backend | `npm ci`, `node --check` on every file, `npm test` (food proxy limits, route allow-list, notification rules), `npm audit` |
| Shared module | `./gradlew :shared:testAndroidHostTest`: 283 tests covering targets, dates, formatting, and every screen's ViewModel |

Locally:

```bash
TEST_DATABASE_URL=postgresql://postgres:postgres@localhost:5432/postgres bash scripts/test_db.sh
cd backend && npm test
cd mobile && ./gradlew :shared:testAndroidHostTest
```

Use `testAndroidHostTest`, not `:shared:allTests`, which also builds the iOS targets.

## Security

- Every table has row-level security. Group members can read each other's activity only where that person's privacy switch allows it. Nobody can write another user's rows.
- The backend holds the service-role key, so it serves only the food proxy and the internal notification run. The old data routes were removed, and a test keeps the route list closed.
- The food proxy is rate limited (30 per minute per IP, 800 per hour overall) and cached.
- Push tokens belong to whoever signed in last on that phone (`claim_device_token`), and are removed on sign-out.
- App backups exclude the session. No cleartext traffic is allowed.
- `SECURITY DEFINER` functions pin `search_path`. Backend-only RPCs are granted to `service_role` only.

## Local setup

**Backend**

```bash
cd backend
npm install
cp .env.example .env   # Supabase URL, service role key, USDA API key, Firebase service account
npm run dev            # GET /health returns {"status":"ok"}
```

**Supabase:** apply `supabase/migrations/*.sql` in filename order on a fresh project, then enable `pg_cron` and `pg_net` for scheduled notifications ([docs/nudge-scheduling.md](docs/nudge-scheduling.md)).

**Mobile:** open `mobile/` in Android Studio. To reach a local backend from the emulator use `http://10.0.2.2:3000`. Cleartext is blocked, so put any exception in a debug-only network security config, never in `src/main`.

## Known limitations

- **iOS does not compile.** The iOS targets are declared, but several `actual`s are missing (photo picker, draft storage, push token). Android is the only shipped platform.
- **Not on the Play Store.** Distribution is by APK. Play would also need in-app account deletion and a hosted privacy policy.

## Conventions worth knowing

- **Days are IST days.** A log date is the date in Asia/Kolkata, and anything before 04:00 still counts as the previous day. The app (`AppTimeZone` and `logDateForNow()` in `core/DateUtils.kt`) and the reminder job (`backend/src/nudgeScheduler.js`) must use the same rule, so change both together.
- **Icons live in `ui/KzIcons.kt`.** It holds copies of the Material icon paths the app uses (`KzIcons.Filled.Add`, `KzIcons.Outlined.Delete`, …). To add one, copy its path data from the Material icons source instead of bringing back the deprecated `material-icons-extended` library.
- **Copy to the clipboard with `rememberCopyText()`** (`ui/CopyText.kt`), not `LocalClipboardManager`, which Compose deprecated.
- **Dependency versions belong in `mobile/gradle/libs.versions.toml`.**
