# JanDrishti Operator Dashboard

React + TypeScript + Vite + Tailwind operator console for the JanDrishti civic reporting backend.

## Scripts

```bash
npm install
cp .env.example .env   # VITE_API_BASE_URL=http://localhost:8000
npm run dev            # http://localhost:5173
npm run typecheck
npm run build
```

## Features

- OTP sign-in for operator accounts (`dev_otp` is shown only when the backend runs with `OTP_DEV_MODE=true`).
- Protected queue with summary cards, status/category filters, debounced search and server-side pagination.
- Report detail: citizen photos, resolution before/after photo, location (OpenStreetMap link), support count, timeline, verification result.
- Operator workflow actions matching backend rules exactly: mark in review, assign/reassign team, start work, reject with reason, add progress note, resolve with an uploaded resolution photo.
- Session handling: access token in memory/localStorage, single-flight refresh on 401, sign-out revokes the refresh token family.

Demo operator (seeded, dev OTP): phone `9000000001`, OTP `123456`.

## Notes

- `src/lib/api.ts` is the single API boundary; never auto-retries non-401 `4xx` responses.
- Tokens are persisted in `localStorage` via `src/lib/session.ts` for demo convenience. Production deployments should prefer httpOnly cookies or a hardened storage strategy.
- Operator endpoints return `403` for citizen accounts; the UI shows an "Operator access required" screen.
- The Docker image (`Dockerfile`) builds the app with `VITE_API_BASE_URL` and serves it via nginx with SPA fallback.
