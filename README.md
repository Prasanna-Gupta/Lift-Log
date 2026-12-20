# KineZen (formerly "RepUp" and "Gym Consistency App")

A gym consistency + accountability app for a fixed friend group of 3. Built around social proof and gentle nudges — deliberately not gamified, no XP/points/competition.

## Stack

- **Mobile:** Kotlin Multiplatform (KMP) + Compose Multiplatform, Android-first. iOS targets are declared but incomplete and do not currently compile — see Known limitations.
- **Backend:** Node.js + Fastify on Render; nudge checks driven by an hourly `pg_cron` call (see [docs/nudge-scheduling.md](docs/nudge-scheduling.md))
- **Database/Auth:** Supabase (PostgreSQL), Google OAuth via browser-based flow (not native Credential Manager — that path reliably fails on our test device)
- **Push:** Firebase Cloud Messaging, HTTP v1 API via `firebase-admin`
- **Food data:** USDA FoodData Central API (live), local dataset import parked

## Structure

```
kinezen/
├── backend/                  Fastify API — auth-gated routes, nudge checks, USDA proxy
├── supabase/
│   ├── migrations/           0001 baseline … 0007, applied in order
│   └── tests/                SQL suites run against a throwaway Postgres
├── scripts/
│   ├── test_db.sh            Build a database from migrations, run every suite
│   └── dump_schema.sh        Re-dump the live schema
├── docs/                     Runbooks
├── mobile/
│   ├── shared/               KMP shared code — all UI, data layer, business logic
│   │   └── src/
│   │       ├── commonMain/
│   │       │   ├── kotlin/com/asur/gymapp/     App entry and shell, plus one package per feature:
│   │       │   │     core/ (Supabase client, models, dates), ui/ (theme, pickers), auth/, onboarding/,
│   │       │   │     feed/, workout/, diet/, progress/, profile/, notifications/
│   │       │   └── composeResources/drawable/  Muscle-group vector drawables + logo
│   │       ├── commonTest/   Unit tests for targets, 1RM, dates
│   │       ├── androidMain/  expect/actual Android implementations
│   │       └── iosMain/      Partial — see Known technical debt
│   └── androidApp/           Android entry point, manifest, launcher icon
└── .github/workflows/ci.yml  SQL suites, backend checks, shared-module unit tests
```

## Status: core app complete, redesigned, functional

Every primary flow is built, wired to Supabase, and has been through a full visual redesign pass (dark theme, consistent card language, flat surfaces, sentence case).

**Built and working:**
- Auth — Google OAuth, browser flow, session persistence
- Onboarding — weight/height ruler pickers (kg/lb, cm/ft-in toggles), date-of-birth wheel picker, activity level, goal
- Workout logging — persistent editable day-cards, full exercise picker (873-exercise library, muscle/equipment filters), SET/KG/REPS entry, workout templates
- Diet logging — USDA food search, portion picker, calculated daily targets (Mifflin-St Jeor)
- Home feed — grouped by user, 3-day activity window, group "trained today" status row
- Streaks — Postgres-trigger-based, single-miss grace rule, correctly excludes empty day-cards (see below)
- Nudges — FCM push, driven by an hourly trigger into `POST /internal/run-checks` (see [docs/nudge-scheduling.md](docs/nudge-scheduling.md))
- Profile — stats, streak heatmap, editable details, per-metric feed visibility toggles (workouts, diet, cardio)
- Progress — PRs with estimated 1RM, volume charts (week/month/all-time), calendar-aligned ranges
- Progress photos — private storage, month-grouped grid, 10 MB image-only bucket
- Cardio — Health Connect sync on Android (sessions + steps), surfaced in the feed

### Known limitations
- **iOS does not compile.** Both iOS targets are declared and `iosApp/` exists, but `DraftStorage`, `registerFcmToken` and `PhotoPickerLauncher` have no `actual` for Native, so `:shared:compileKotlinIosSimulatorArm64` fails. Android builds are unaffected, which is why this stayed invisible. Either the three get implemented or the targets should come out.
- **Nudge delivery depends on an external trigger.** The backend is deployed on Render's free plan, which spins the service down after 15 idle minutes, so the in-process `node-cron` timer cannot be relied on. An hourly `pg_cron` + `pg_net` call into `POST /internal/run-checks` drives the checks instead; without that configured, nudges only fire when the service happens to be awake. Setup and verification: [docs/nudge-scheduling.md](docs/nudge-scheduling.md).
- **USDA food search hits the live API per request.** Local database import (Foundation Foods + SR Legacy datasets) is parked pending manual download — the sandbox environment can't reach `fdc.nal.usda.gov`.
- **No body measurements feature.** Distinct from progress photos; no schema or screen exists yet.
- **Home feed entries aren't tappable** — no detail screen behind a feed card yet.
- **No dedicated nudges settings screen** — cutoff time + on/off toggle live on Profile only.
- **No body-weight trend chart** on Progress, despite `body_weight_logs` having the data.

### Known technical debt
- **No ViewModels.** All screen state lives in `remember { mutableStateOf(...) }` — 109 of them across 10 screens, with `ProfileScreen` at 28 and `HomeFeedScreen` at 24. State is lost on rotation, navigating back re-runs every fetch, and screen logic can't be unit-tested. `lifecycle-viewmodel-compose` is already a declared dependency and entirely unused. The next planned refactor, screen by screen.
- **The three largest screens are 870–1080 lines each**, mixing layout, state and data access in one file.
- **`LocalClipboardManager` is deprecated** (2 sites in `HomeFeedScreen`). The replacement, `LocalClipboard`, has a suspending setter and needs a `ClipEntry`, which may want expect/actual.
- **`materialIconsExtended` is pinned to 1.7.3 and deprecated** — Compose steers towards Material Symbols vector resources, which is a per-icon migration.
- **`firebase-messaging-ktx` is hardcoded at 24.1.0** in `androidMain` while the version catalog declares an unused 25.1.1. Aligning them bumps the FCM client and wants an on-device test.
- **The 4 AM day boundary is computed differently on each side.** The client uses the device timezone, the backend uses IST explicitly. They agree until a user travels.
- **`calculateTargets` validates nothing.** Onboarding uses bounded pickers so bad input isn't reachable today, but a negative weight would produce negative targets.
- **The first-ever streak insert has no `on conflict`** and `streaks.user_id` is unique, so two concurrent first-set saves for one user would collide and fail the save. Needs two devices at once for a brand-new user.

### Fixed this cycle, worth knowing about
- **Empty day-cards no longer inflate anything.** Creating a `workouts` row used to count as a "workout" for streaks, Profile stats, Progress totals, and the group feed — even with zero sets logged. Streak and feed triggers were moved from firing on `workouts` insert to firing on `workout_sets` insert (first set logged = the real "did a workout" event). Historical bad data was cleaned up; a `streaks.current_streak`/`longest_streak` inconsistency from before the fix was left as-is rather than retroactively recalculated.
- **`kotlinx.datetime.Clock` unresolved under Kotlin 2.4.10.** kotlinx-datetime's `Clock` re-export doesn't resolve `.System` cleanly against newer Kotlin during metadata/iOS compilation (Android compiled fine throughout, which is what made this hard to diagnose). Fix: import `Clock` from `kotlin.time` directly with `@OptIn(ExperimentalTime::class)`, not from `kotlinx.datetime`.
- Various `String.format`/JVM-only calls replaced with KMP-safe equivalents (these silently compile on Android but break iOS).
- Compose Multiplatform's resource loader **cannot decode raw SVG on Android** — the 18 muscle-group illustrations had to be converted to Android Vector Drawable XML, not left as `.svg`, despite living in the same `composeResources/drawable/` folder either way.

## Testing and CI

Three jobs run on every pull request and every push to `main`:

| Job | What it does |
| --- | --- |
| Migrations and SQL tests | Builds a database from `supabase/migrations/` against a throwaway Postgres 17, then runs all 7 suites in `supabase/tests/` |
| Backend | `npm ci`, `node --check` on every source file, and `npm audit --omit=dev --audit-level=high` (enforcing) |
| Shared module unit tests | `./gradlew :shared:testAndroidHostTest` — 29 tests in `commonTest` |

The SQL suites cover the streak state machine, RLS on the feed, the signup
trigger, storage policies, the cardio feed triggers, the template RPC, and the
`logged_workouts` view. The Kotlin tests cover the Mifflin-St Jeor targets,
Epley 1RM, the week/month volume buckets and the 4 AM date rollover; their
expected values were derived from the formulas rather than read off the
implementation.

Locally: `bash scripts/test_db.sh` (needs `TEST_DATABASE_URL`) and
`cd mobile && ./gradlew :shared:testAndroidHostTest`. Not `:shared:allTests` —
that pulls in the iOS targets, which do not compile.

## Security

All 22 tables have RLS enabled, with 43 policies. Beyond that, migration 0004
closed a set of holes found by auditing the live database:

- `profile_summary`, a view exposing every user's email and date of birth, was dropped
- `feed_items` ran with owner rights, bypassing RLS for any caller; it is now `security_invoker`
- `get_group_leaderboard_internal` and `get_user_max_weight` were executable by `anon`; they are now granted to `service_role` only
- the remaining RPCs had `anon` execute revoked and `authenticated` granted explicitly

Every `SECURITY DEFINER` function pins `search_path`. Migration 0006 added a
size limit and an image-only MIME allow-list to the progress-photos bucket,
which previously accepted arbitrary files of any size, and recorded the
`auth.users` signup trigger that `pg_dump` had missed.

## Local setup

### Backend
```bash
cd backend
npm install
cp .env.example .env   # fill in Supabase URL, service role key, USDA API key
npm run dev
```
`/health` should return `{"status":"ok"}`.

### Supabase
Apply `supabase/migrations/*.sql` **in filename order** on a fresh project — 0001 is the full baseline (tables, RLS policies, exercise library seed, streak and feed triggers); 0002 onwards build on it. `pg_cron` and `pg_net` need enabling from Database → Extensions for nudge delivery.

To run the SQL suites against a throwaway database:
```bash
TEST_DATABASE_URL=postgresql://postgres:postgres@localhost:5432/postgres bash scripts/test_db.sh
```

### Mobile
Open `mobile/` in Android Studio. Point the shared module's Supabase client at your project URL/anon key. For a locally running backend from an Android emulator, use `http://10.0.2.2:3000`; from a physical device on the same network, use your machine's LAN IP (plain HTTP is blocked by default: add a cleartext exception in a debug-only `src/debug/res/xml/network_security_config.xml` rather than in `src/main`, so release builds never allow it).

### Release builds
The version is `versionName` in `mobile/version.properties` (`MAJOR.MINOR.PATCH`); `versionCode` is derived from it (1.2.3 becomes 10203), so bump the name for every Play Store upload. Release builds are signed with the upload key named in `mobile/keystore.properties` (git-ignored; copy `keystore.properties.example`). Without that file they fall back to the debug key, which is fine for `installRelease` on your own phone but can't be uploaded. Keep the `.jks` outside the repo and back it up. Build the Play bundle with `./gradlew :androidApp:bundleRelease`.

## Next up

1. **ViewModel refactor**, screen by screen, smallest first — the largest item above.
2. **Body-weight trend chart** on Progress. `body_weight_logs` already holds the data.
3. **Home feed tap-through** to a detail screen.
4. **Dedicated nudges settings screen**, currently buried in Profile.
5. **Body measurements** — the only one of these needing new schema.
6. **Decide on iOS**: implement the three missing `actual`s or drop the targets.

Then a visual pass: logo, launcher icons, typography.
