# Architecture — Amanda — BizKit Studio CornerSite

## Shape

A single Angular 22 application (standalone components, signals, zoneless) built by `@angular/build:application` into static files at `dist/amanda-labs/browser`.

| Route | Page | Loading |
| --- | --- | --- |
| `/` | Home: Labs launcher, studio mini-site, Template Studio + 22 starter cards, Pindrop Pop, FAQ, Under the hood, shortcut band, note form | lazy `home` chunk |
| `/lab/:id` | One of 13 lab demos, with prev/next links and optional Puter AI on CC and Disco | lazy `lab-detail` chunk |
| `/cloud` | CornerSite Cloud: list manager, BYO Groq, BYO DeepSeek, Puter status | lazy `cloud` chunk |
| `/under-the-hood` | Under the hood, Execs + CTO.new, Amanda Supercomputer, plugin harness | lazy `under-the-hood` chunk |
| `/supergod` | Software Factory Creation Loop, twin link, export pack, publish status | lazy `supergod` chunk |
| `**` | Redirect to `/` | — |

`server.mjs` and `worker.js` both serve real files directly and send other paths to `index.html`, so deep links work on the dev server and in a Sites worker.

## Layers

1. **Shell and pages** — `src/app/app.*`, `app.routes.ts`, `pages/*`, `components/*`. Self-hosted fonts (`src/fonts.css`, `public/fonts/*`) load no Google resource.
2. **Local-first data** — `localStorage` for:
   - CornerSite List (`amanda-labs:cornersite-list:v1`)
   - BYO keys and models (`amanda-labs:byo:v1:key:<provider>`, `amanda-labs:byo:v1:model:<provider>`)
   - plugin switches (`amanda-labs:plugins:v1`)
   - Supercomputer run log (`amanda-labs:supercomputer:log:v1`, max 12 entries)
   - Pindrop Pop best score
3. **BYO inference** — `ByoAiService.run()` calls `https://api.groq.com/openai/v1/chat/completions` or `https://api.deepseek.com/chat/completions` with `Authorization: Bearer <key from localStorage>`. No server proxy. `runDemo()` is local text, always labelled Demo mode. Invalid keys, network failures, and provider errors are shown as messages.
4. **Optional Puter layer** — `PuterService` injects `https://js.puter.com/v2/` only when the user presses Connect Puter. Real calls: `puter.auth.signIn/isSignedIn/signOut/getUser`, `puter.kv.set/get`, `puter.fs.write`, `puter.ai.chat`. The list manager syncs to KV key `amanda-labs:cornersite-list:v1`; the Puter panel writes a snapshot KV key plus `amanda-labs-preview.json`.
5. **Export and hosting** — `freebuff-site.json` points at `worker.js` with `assetsDirectory: dist/amanda-labs/browser`. The site id is `9822aac4-a7b6-4182-8f34-09664cd4d4cf` (`.sites/amanda-labs-site-id.txt`).

## Data flow: CornerSite List

```
form / row action -> CornerListService signal -> localStorage write
                                          \-> if Puter signed in: 700 ms debounce -> puter.kv.set(key, payload)
load / "Load from Puter KV" -> puter.kv.get(key) -> validated items -> signal + localStorage
export -> Blob download cornersite-list.json
import -> File.text() -> validated items (replace) -> signal + localStorage
```

## Data flow: Supercomputer job

```
add to queue -> execute()
  provider = local   -> runLocal(preset) reads CornerListService, LAB_TOOLS, AI_STUDIO_STARTERS
  provider = groq    -> byo.run('groq', preset.prompt + context)
  provider = deepseek-> byo.run('deepseek', preset.prompt + context)
  custom + local     -> blocked with a clear message
result -> run log signal -> localStorage (max 12) -> rendered output
```

## Styling

- `src/styles.css` — base, mini-site, contact, footer, mobile CTA
- `src/labs.css` — labs launcher, lab detail, demo stubs, Template Studio, Pindrop Pop
- `src/studio.css` — starter shelf, Cloud, BYO panels, Execs, Supercomputer, plugins, Supergod
- `angular.json` loads `fonts.css`, `styles.css`, `labs.css`, `studio.css` in that order.

## Known design limits

- Keys in `localStorage` are readable by any script on the same origin. This is the honest cost of a BYO client-side harness with no backend.
- Live provider calls depend on provider CORS. Both Groq and DeepSeek answered a browser request with HTTP 401 for an invalid key during checks, which shows the browser path reaches them.
- Puter's popup sign-in cannot be completed without a Puter account; the SDK load and popup were observed only.
