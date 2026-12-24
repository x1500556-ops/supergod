# Software Factory Creation Loop — Supergod Repo

Two builds share one idea: this Freebuff app and the Google AI Studio twin at <https://client0-amanda-bizkit-cornersite-labs.ai.studio>.

```
Idea -> Prompt -> Build -> Cross templates -> BYO backend -> Game / Labs -> Publish -> Export to supergod repo -> Remix
```

| # | Step | State on 2026-12-24 | Where |
| --- | --- | --- | --- |
| 1 | Idea | Warm CornerSite studio + lab bench of small-business demos | AI Studio twin, `/` |
| 2 | Prompt | 4 prompt chips + 22 AI Studio starter names, keyword preview builder | `/` → `#templates` |
| 3 | Build | `npm run build` passes (Angular 22, lazy routes, static output) | `src/`, `dist/amanda-labs/browser` |
| 4 | Cross templates | 22 selectable starter cards (list below) on 4 layouts; Preview / Code / Split, Remix, Share | `/` → `#templates` |
| 5 | BYO backend | CornerSite List (local + Puter KV + JSON), BYO Groq and DeepSeek panels with key + model picker + Demo mode | `/cloud` |
| 6 | Game / Labs | 13 labs, Pindrop Pop, Execs + CTO.new, Supercomputer, plugin harness | `/`, `/under-the-hood` |
| 7 | Publish | **BLOCKED**: `published_site_limit`, 20 of 20 published sites on the Free plan. No site unpublished. No upgrade. | Sites panel |
| 8 | Export | README, `.env.example`, docs, manifest → `x1500556-ops/supergod/amanda-bizkit-cornersite/` | GitHub |
| 9 | Remix | Pick another starter card, Remix, Share; repeat the loop in the twin | `/` → `#templates` |

## The 22 AI Studio starter names (labels only; layouts are original)

Create an Android app · Create editable slides · Create a website · Create a game · Visualize in 3D · Analyze images · Generate images · Edit images · Use search data · Generate videos · Generate speech · Use Google Maps data · Use AI features · Use Google Workspace APIs · Analyze video · Transcribe audio · Finance Report & Explorer · Narrated Storybook Maker · Chat with your CSV · Interactive Data Dashboard · 3D Product Landing Page · Event & Conference Website

No Google or AI Studio service is called. Names map the founder's reference list checked 2026-12-24.

## Publish path (needs founder approval)

1. Open the Freebuff **Sites** panel.
2. Either press **Unpublish** on one older published site (keeps its data and URL), or upgrade the plan at <https://freebuff.com/plans?source=sites_limit>.
3. Deploy site `9822aac4-a7b6-4182-8f34-09664cd4d4cf`, environment **preview**, manifest `freebuff-site.json`.
4. Confirm the preview loads `/`, `/cloud`, `/under-the-hood`, `/supergod`, and a deep lab link.
5. Publish the preview environment. Do not publish production without approval.

## GitHub export

The existing public repo `x1500556-ops/supergod` (an Android/Gradle project) is left untouched. This project was added as a subfolder `amanda-bizkit-cornersite/` with the README, `.env.example`, docs, and manifest. To push the full source later, the founder can copy the workspace into that folder and commit, or connect the repo to a new Freebuff project. No credentials are stored in this project.
