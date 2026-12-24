# Decisions log — Execs + CTO.new review board

`CTO.new` in this project is a named review board inside the demo, not a live CTO.new account or agent. Exec roles are hats, not people. These decisions are shown live on `/under-the-hood#execs`.

| ID | Decision | Status | Notes |
| --- | --- | --- | --- |
| D1 | Real Angular app, not a static mock | Accepted | Angular 22, standalone components, signals, lazy routes. `npm run build` passes. |
| D2 | Local-first list, Puter KV as the optional cloud copy | Accepted | Every edit writes `localStorage` first. When Puter is signed in, the list syncs to KV key `amanda-labs:cornersite-list:v1` after a 700 ms debounce, with manual push and pull buttons. |
| D3 | BYO keys stay in the browser | Accepted | Groq and DeepSeek keys live in `localStorage` only. Calls go from the browser to the provider. No shared key, no proxy. Demo mode is always labelled. |
| D4 | No fake plugins or fake AI | Accepted | MCP.io, GitReverse, and Clu REA are harness switches with no endpoint and honest status. Only DeepSeek reaches a live path, through the BYO harness. |
| D5 | Publish only after founder approval | **Blocked** | Freebuff Sites refused the preview deploy with `published_site_limit`: Free plan allows 20 published sites; the account has 20. No older site was unpublished. The plan was not upgraded. |
| D6 | Export to the supergod repo | Accepted | README, `.env.example` (no real keys), docs, and `supergod.manifest.json` go to `x1500556-ops/supergod` under `amanda-bizkit-cornersite/`, so the existing repo content stays untouched. |

## Waiting on the founder

- Approve one publish path: unpublish one older Freebuff site, or upgrade the plan at <https://freebuff.com/plans?source=sites_limit>.
- Add real contact details before launch: email, phone, and service area are bracketed placeholders.
- Confirm the Google AI Studio twin (<https://client0-amanda-bizkit-cornersite-labs.ai.studio>) shows the same 22 starter names.
- Connect Puter once and check the list sync end to end with a real account.

## Why these choices

**No backend for BYO keys.** The site is static on purpose. A backend would need to hold or forward keys, which the founder did not ask for. The cost is that keys live in browser storage, and the UI says so in the password field note.

**Puter optional.** Local demos, the list, the game, and both BYO panels work with no account. Puter adds real sign-in, KV, files, and AI, and loads only on demand.

**No fake integrations.** A harness switch without an endpoint says "Not connected". A model call without a key says "Blocked" or "Demo mode". CTO.new is a review board, not an agent.

**Publish blocked, reported clearly.** The Sites quota is a real external limit. The build is publish-ready (`npm run build` passes, `freebuff-site.json` and `worker.js` exist, the site record exists); only the publish step waits on founder approval.
