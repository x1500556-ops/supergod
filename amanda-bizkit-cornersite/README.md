# Amanda — BizKit Studio CornerSite · CornerSite Labs

A mobile-first studio site and a lab bench of hands-on demos for small businesses, built with **Angular 22** and an optional **Puter.js** layer.

**Exported to:** [`x1500556-ops/supergod`](https://github.com/x1500556-ops/supergod) → [`amanda-bizkit-cornersite/`](https://github.com/x1500556-ops/supergod/tree/main/amanda-bizkit-cornersite)

## Links

| What | Link |
| --- | --- |
| Google AI Studio twin | https://client0-amanda-bizkit-cornersite-labs.ai.studio |
| Live preview (chat dev server) | https://pv-41888e913fb5-agent37-8e202ed0-53c1-4883-a362-e53cc4db3a5e.freebuff.site/ |
| Supergod repo folder | https://github.com/x1500556-ops/supergod/tree/main/amanda-bizkit-cornersite |

> **Publish status: BLOCKED.** The Freebuff Sites preview deploy is refused with `published_site_limit`. The Free plan allows 20 published sites and the account already has 20. No older site was unpublished, and the plan was not upgraded. The live preview above runs on the chat dev server, not on Freebuff Sites. See [Publishing](#publishing) for the exact founder steps.

## What is in the build

- **Studio mini-site:** warm hero, BizKit Studio / CornerSite / Pindrop BYO offers, three steps, BYO checklist, FAQ, local-only note form, footer, sticky mobile call to action. Contact details, prices, and turnaround stay as bracketed placeholders until the founder fills them in.
- **CornerSite Labs launcher:** 13 lab cards (Featured: Flow Music, Pillowfort, Stitch, Tabletop, CC. Be first to try: Pillowfort, Stitch Loop, Co-Scientist Workbench, Tabletop, Learn Your Way, Vantage, AI Edge Eloquent. Studio originals: Stax, Disco, Opal). Each card opens a working local demo at `/lab/<id>`.
- **Template Studio and 22 AI Studio starter cards:** Create an Android app, Create editable slides, Create a website, Create a game, Visualize in 3D, Analyze images, Generate images, Edit images, Use search data, Generate videos, Generate speech, Use Google Maps data, Use AI features, Use Google Workspace APIs, Analyze video, Transcribe audio, Finance Report & Explorer, Narrated Storybook Maker, Chat with your CSV, Interactive Data Dashboard, 3D Product Landing Page, Event & Conference Website. Names are labels from the founder's reference list only. Every blurb, layout, and headline is original. No Google or AI Studio service is called.
- **Template patterns:** app gallery, prompt-to-app starter chips, Preview / Code / Split view, Remix, Share. All local.
- **Pindrop Pop game:** 30-second round, falling pins, golden pins worth 2, pause, restart, best score, keyboard support.
- **CornerSite Cloud (`/cloud`):** working list manager (add, edit, search, filter, delete, status), saved in `localStorage` and synced to Puter KV when connected, plus JSON export / import. BYO Groq inference and BYO DeepSeek harness: own key in a password field, browser `localStorage` only, model picker, live call from the browser, labelled Demo mode with no key. Puter sign-in / files / KV status panel.
- **Control room (`/under-the-hood`):** Under the hood architecture, Execs + CTO.new board (live counts, architecture layers, decisions log, approval queue), Amanda Supercomputer task queue (five real local jobs plus BYO Groq / DeepSeek runs, run log, outputs), and the plugin harness (MCP.io, GitReverse, DeepSeek, Clu REA) with toggles and honest status labels.
- **Supergod Repo (`/supergod`):** the nine-step Software Factory Creation Loop, the twin link, the export pack, build commands, and the true publish status.

## Build and run

Needs Node 24+ and npm 11+.

```bash
npm ci                 # install exact dependencies from the lockfile
npm run build          # build to dist/amanda-labs/browser
node server.mjs        # serve the built site on http://localhost:3000
```

- `PORT=8080 node server.mjs` runs on another port.
- `npm start` starts the Angular dev server on `http://localhost:4200/`.
- The build is a single-page app. `server.mjs` and `worker.js` both fall back to `index.html` for routes such as `/cloud`, `/supergod`, and `/lab/cc`.

## Keys, env, and live calls

- **No real keys are in this repo.** `.env.example` holds empty placeholders.
- **BYO Groq / DeepSeek:** keys are typed into the page and kept in browser `localStorage` only (`amanda-labs:byo:v1:key:groq`, `amanda-labs:byo:v1:key:deepseek`). A live call goes from the browser tab directly to `api.groq.com` or `api.deepseek.com`. No app server holds or forwards a key.
- **Demo mode:** with no key saved, the BYO panels and Supercomputer entries say "Demo mode" or "Blocked" and make no network call.
- **Puter (optional):** `puter.js` loads from `https://js.puter.com/v2/` only after the user presses **Connect Puter**. It adds sign-in, a list sync to KV key `amanda-labs:cornersite-list:v1`, a snapshot KV key plus `amanda-labs-preview.json` file, and Puter AI on CC and Disco. Local demos need no account.
- **Plugin harness:** MCP.io, GitReverse, and Clu REA are toggles only, with no endpoint. Only DeepSeek is wired to a live path, through the BYO harness.

## Verified in the workspace (2026-12-24)

- `npm run build` passes. Initial bundle ~380 kB raw / ~87 kB transfer, with lazy chunks for home, lab detail, cloud, under-the-hood, and supergod.
- Browser tests on the dev preview (500 px wide): list add / edit / search / filter / delete / status / import / export / reload persistence; Groq and DeepSeek panels in Demo mode; live calls with a fake key returned real HTTP 401 responses from both providers (so browser CORS works; a valid key was not available to test a successful answer); template starter selection and Remix; Supercomputer local jobs, custom-prompt blocking, and missing-key error; plugin toggles; Supergod page; Pindrop Pop round.

## Not verified or still blocked

- A successful Puter sign-in, KV sync, file write, or Puter AI answer with a real account (no Puter account was available). The popup opens and the SDK loads.
- A successful live Groq or DeepSeek answer (only invalid-key 401 responses were observed).
- Desktop layout was not visually reviewed; only the 500 px view was checked.
- Public Freebuff Sites publish (blocked at 20 sites).

## Publishing

Current state: **blocked, unchanged.** No older site was unpublished. The plan was not upgraded.

To publish with founder approval, pick one path:

1. **Free a slot:** open the Freebuff **Sites** panel, pick one older published site, and press **Unpublish**. This keeps its data and URL.
2. **Or upgrade the plan** at <https://freebuff.com/plans?source=sites_limit>.

Then run the deploy for site `9822aac4-a7b6-4182-8f34-09664cd4d4cf`, environment **preview** (manifest `freebuff-site.json`, folder `.sites/` holds the site id), confirm the preview works, and only then publish the preview environment. Do not publish production without approval.

## Honest limits

- This is an independent demo for Client0 Amanda. It is **not affiliated with Google**. Tool names and AI Studio starter names map the founder's reference list checked 2026-12-24; all artwork, descriptions, and demos are original. Template patterns are UI inspiration only.
- CTO.new is a named review board inside the demo, not a live account or agent. Exec roles are hats, not people.
- Contact details, prices, and turnaround times are placeholders. The note form is local-only and sends nothing.
- Starter names that mention Google products (Google Maps, Google Workspace) call no Google service. Location and task fields are placeholders.

## Project map

```
src/app/app.routes.ts                 /, /lab/:id, /cloud, /under-the-hood, /supergod
src/app/data/tools.ts                 13 lab tools
src/app/data/ai-studio-starters.ts    22 AI Studio starter cards
src/app/data/supergod.ts              loop links, export facts, publish status
src/app/core/puter.service.ts         lazy Puter.js loader, auth, KV, FS, AI
src/app/core/byo-ai.service.ts        BYO Groq + DeepSeek keys, models, live + demo
src/app/core/cornersite-list.service.ts  local-first list + Puter KV sync
src/app/components/template-studio/   gallery, chips, 22 starters, preview/code/split
src/app/components/pindrop-game/      Pindrop Pop
src/app/components/byo-panel/         reusable BYO panel
src/app/components/execs-board/       dashboard, architecture, decisions
src/app/components/supercomputer/     queue, local workers, BYO runs, run log
src/app/components/plugin-harness/    MCP.io, GitReverse, DeepSeek, Clu REA
src/app/pages/cloud/ pages/supergod/  cloud and loop pages
src/styles.css src/labs.css src/studio.css src/fonts.css
public/fonts/                         self-hosted Bricolage Grotesque + DM Sans
server.mjs worker.js freebuff-site.json  local preview and Sites manifest
docs/                                 architecture, decisions, factory loop
```
