# Neotica Forum Publisher

An Android app (Kotlin + Jetpack Compose) for writing, previewing, editing, and publishing Markdown posts directly to the **Neotica Forum** on [`laetuz/neotica-kobweb`](https://github.com/laetuz/neotica-kobweb) using the GitHub REST API. No custom backend — the app commits `.md` + image files straight to GitHub, and Cloudflare Pages deploys them.

## Features

- **Drafts & Published home** — local Room-backed drafts with topic filters, plus a pull-to-refresh list of published posts loaded from GitHub.
- **Post composer** — collapsible metadata section (title, slug, summary, topic dropdown with the five presets plus a **Custom topic…** text field, prefix chips, tags, date picker, sticky, cover image + banner toggle), Markdown editor with a formatting toolbar (`H2`, `H3`, **Bold**, *Italic*, Quote, Code, Link, Insert Image), and a live preview in the Dark Neotica Indigo theme.
- **On-device image pipeline** — Android Photo Picker → EXIF-aware decode → downscale to max 1280px → WebP quality 82 on Android 11+ (JPEG fallback on older encoders) → compressed size badge shown per attachment.
- **Atomic publishing** — the markdown file and every queued image are uploaded as blobs and committed together in **one Git commit** via the Git Data API, so Cloudflare Pages runs one build instead of several.
- **Two publish modes** — *Direct to main* (instant deploy) or *PR from production* (commit to `production`, then open or update a PR into `main`).
- **Edit published posts** — lists the markdown directory from GitHub, parses frontmatter into the composer, and re-commits changes (`forum: update "<slug>"`). The slug is fixed while editing so the public URL never breaks.
- **Secure token storage** — the fine-grained GitHub PAT is encrypted with AES-256-GCM using a key held in the Android Keystore.

## Repository contract (`laetuz/neotica-kobweb`)

- Branches: `main` (production), `production` (staging/PR branch).
- Forum markdown: `site/src/jsMain/resources/markdown/forum/<PascalCaseName>.md`
  - **Kobweb rule:** the file name must be a valid Kotlin identifier in PascalCase with letters and digits only — no hyphens or spaces (e.g. `WhyHoloUiAgedWell.md`). If the PascalCase name would start with a digit, the app prefixes `Post` (e.g. `Post2026Roadmap.md`).
  - The public URL comes from `routeOverride` in the frontmatter (e.g. `why-holo-ui-aged-well` → `https://neotica.id/forum/why-holo-ui-aged-well`).
- Forum images: `site/src/jsMain/resources/public/forum/<filename>.webp` (or `.jpg` when the JPEG fallback is used), referenced in Markdown as `/forum/<filename>.webp`.

Generated frontmatter:

```markdown
---
layout: .components.layouts.ForumPostLayout
routeOverride: why-holo-ui-aged-well
title: "Why Holo UI Aged Well"
summary: "A concise 1–2 sentence summary."
topic: HoloMarket
tags: Legacy Android, Engineering
prefix: Opinion
author: Martin
role: Neotica Maintainer
date: "2026-12-29"
sticky: false
image: /forum/why-holo-ui-aged-well-cover.webp
show_cover: true
---
```

`image` and `show_cover` are omitted when no cover image is set, and `tags` is omitted when empty.

`topic` normally uses one of the five presets (`HoloMarket`, `Neoverse`, `MiniDroid`, `Legacy Android`, `Ecosystem`), but the composer also offers **Custom topic…** for YAML-safe single-line values (letters, digits, spaces and `& + / . _ -`, max 40 characters). Drafts/Published topic filter chips automatically include every custom topic present in your drafts or published posts, and the website's `/forum` filter tabs pick up custom topics from posts automatically.

## GitHub token setup

Create a **fine-grained personal access token** (GitHub → Settings → Developer settings → Fine-grained tokens):

- Repository access: **Only select repositories → `laetuz/neotica-kobweb`**
- Permissions: **Contents: Read and write**, **Pull requests: Read and write** (Metadata: Read is added automatically)

Paste it into the app's **Settings** screen and tap **Test Connection** (`GET /repos/laetuz/neotica-kobweb`). The token is masked in the UI and stored encrypted on device.

## Build

Requirements: JDK 17+ (JDK 21 works) and Android SDK Platform 36.

```bash
./gradlew :app:testDebugUnitTest    # unit tests (frontmatter, slug, payloads, publish flow)
./gradlew :app:assembleDebug        # debug APK → app/build/outputs/apk/debug/app-debug.apk
```

Or open the project folder in Android Studio.

- `applicationId`: `id.neotica.forumpublisher`
- `minSdk`: 28 (Android 9), `targetSdk` / `compileSdk`: 36
- WebP encoding (`WEBP_LOSSY`, quality 82) is used on Android 11 (API 30)+; Android 9–10 fall back to JPEG quality 85.
- Release builds use R8 (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`), reducing the release APK from ~48 MB to ~3.8 MB. `proguard-rules.pro` keeps our `kotlinx.serialization` DTO serializers and silences Markwon's optional SVG/GIF decoders (not bundled).

## CI/CD

- **`.github/workflows/ci.yml`** — runs on every push to `main` and on pull requests: JDK 17, Android SDK 36, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, uploads test reports and the debug APK as workflow artifacts. No secrets required.
- **`.github/workflows/release.yml`** — runs on tag pushes matching `v*` or manually from the Actions tab (`Release` → `Run workflow` with a version input, optional pre-release flag):
  - Builds a signed release APK (`versionName` from the tag/input without the leading `v`, `versionCode` from the workflow run number).
  - Verifies the APK signature with `apksigner` before publishing.
  - Creates a GitHub Release with auto-generated notes and attaches `neotica-forum-publisher-v<version>.apk` (re-running the workflow for the same tag replaces the asset).

Required repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64` of the release keystore (`.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | key alias (e.g. `neotica-forum-publisher`) |
| `ANDROID_KEY_PASSWORD` | key password |

The release signing config is read from the environment, so `assembleRelease` uses it only when all four `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` variables are set locally (otherwise the release build is unsigned). Keep the keystore file and its credentials backed up somewhere safe outside the repository — losing them prevents updating releases under the same signing identity. `.gitignore` excludes `*.jks` / `*.keystore`.

Cutting a release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

## Project structure

```
app/src/main/java/id/neotica/forumpublisher/
├─ NeoticaForumApp.kt / AppContainer.kt / MainActivity.kt
├─ domain/       FrontmatterCodec, ForumFrontmatter, Slug, ForumPaths, CommitPlan, MarkdownEditing
├─ data/github/  GitHubApi (Ktor + kotlinx.serialization), DTO models
├─ data/local/   Room drafts + images, DraftRepository, SettingsRepository, SecureTokenStore (Keystore)
├─ data/posts/   ForumPublisher (atomic Git Data API flow), PublishedPostRepository
├─ media/        ImageCompressor
└─ ui/           theme, home, composer (with MarkdownPreview via Markwon), settings
```

## Tests

- `FrontmatterCodecTest` — exact serialization order, escaping (`"` `\` `:` newlines), round-trips, missing/optional fields, CRLF input, invalid frontmatter.
- `SlugTest` — slug generation, validation, PascalCase file names, numeric-prefix handling.
- `GitHubPayloadsTest` — blob base64 encoding, tree entries, commit/PR text, repo file ordering, base64 content decoding.
- `MarkdownEditingTest` — selection wrapping, line-prefix toggling, cursor insertion.
- `ForumPublisherTest` — Ktor MockEngine tests for the direct commit flow, slug/file conflict guard, and the production-branch + PR flow.

## Notes and limits

- Editing a published post keeps the original `.md` file name and slug; title/summary/body/images/frontmatter can change. Unknown frontmatter fields from hand-written files are not preserved when re-committed.
- Replacing/removing a cover or inline image only updates references in the new markdown; old image files remain in the repository.
- PR mode reuses an already-open pull request from `production` into `main` if one exists.
- If a branch moves between reading the base commit and updating the ref, publishing fails cleanly with a retry message (no partial commit is made to the branch).
