# Janata Service Point

Local service marketplace for one town (customers, workers, admin). Rust backend (`backend/`: Axum + SQLx, PostgreSQL + PostGIS), a React web app (`web/`), and a native Kotlin / Jetpack Compose Material 3 Android app (`android/`) for all roles. Run the backend + web stack with `cd backend && docker compose up -d --build`, then open http://localhost:3000 (or build `JanataServicePoint.apk` with `android\build-apk.ps1`).

## Documentation is the source of truth
- All requirements, schema, API and guides live in `docs/` (start at `docs/README.md`).
- **Always use the `docs-sync` skill** for any change to this project: search the docs before changing anything, then update every affected doc and add an entry to `docs/CHANGELOG.md` after. A change is not done until the docs match.
- Schema changes go in a new numbered migration, never as edits to an applied one.
