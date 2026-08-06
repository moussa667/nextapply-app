# Sprint 7 Demo Setup

## Auto seed

The local profile now enables demo data automatically with:

```properties
app.demo.seed.enabled=true
```

This keeps production-like environments clean by default because the flag stays `false` in `application.properties`.

## Demo accounts

- `demo@nextapply.app` / `demo12345`
- `showcase@nextapply.app` / `demo12345`

Both accounts are seeded with safe, fake data only.

## What is seeded

- 2 demo accounts
- custom message templates for each demo account
- realistic applications with multiple company types and channels
- contacts on selected applications
- active, overdue, and future actions
- archived applications
- blocked lanes (`INTERVIEW`, `TECHNICAL_TEST`, `REJECTED`, `HIRED`, `doNotFollowUp`)
- reminders already stabilized so the app is immediately demoable

## Suggested demo flow

1. Sign in with `demo@nextapply.app`.
2. Open the dashboard to show non-empty summary cards and recent pipeline activity.
3. Open the actions page to show:
   - overdue work
   - actions due today
   - nudge vs formal follow-up behavior
4. Open `Intelligenticap` or `Northbridge Bank` from applications:
   - show contacts
   - show recommendation/action context
   - show status history
5. Open templates to show system templates plus user-owned demo templates.
6. Open settings/profile to show the hardened account area.
7. Log out, then sign in with `showcase@nextapply.app` to demonstrate data isolation.

## Notes

- The seed is idempotent at startup: if `demo@nextapply.app` already exists, the seeder skips.
- Demo emails use the `@nextapply.app` domain and contain no sensitive data.
