# Verification record

Checked on 2026-12-15 in the project workspace. The latest source and artifacts are **1.0.3**;
the independent in-game report was run against the earlier 1.0.0 artifacts.

## 1.0.3 timing, route remarks and silent refresh

Both loader projects passed `gradlew clean test build --offline`: **44 tests, 0 failures, 0
errors, 0 skipped** in each (up from 30). The new cases cover the complete arrival wording bands and
millisecond floor, YMTR `||` name splitting and round-tripping, and the live-state machine
(silent refresh, payload equality, out-of-order replies, target switches, failures/timeouts,
empty results and top-up precedence). The end-to-end details and the exact artifact hashes
are in [`V1.0.3-QA-REPORT.md`](../test-lab/2026-12-15-v103/V1.0.3-QA-REPORT.md).

In-game, Fabric and Forge both loaded the rebuilt 1.0.3 jars and displayed the remarks
`快车`, `区间车`, `下行` and `上行` from real YMTR route names. Fabric's station page showed
the new `即将到站` and `不到1分钟` wording with destination still present and the route remark
on the platform line. Frame-by-frame checks over 13.74 seconds on the Fabric home, 18.71
seconds on its online-train card and 10.02 seconds on the Forge home found no replacement of
unchanged text; a delayed scoreboard change changed Fabric's displayed balance from `$1149`
to `$1150` once without an ellipsis. The Forge QA world had no passenger train in service,
so minute/second boundary output was verified deterministically on both loaders and visually
on Fabric; Forge covered startup, registration, the home refresh and remarked route screens.
Raw worlds, logs and captures remain local; only cropped evidence without player names or
paths is recorded in the report.

## 1.0.2 branding and packaging checks

This is an asset and metadata update over 1.0.1; the app, network and live-data code is
unchanged. Both `fabric` and `forge` successfully ran `gradlew test build`: **30 tests, 0
failures, 0 errors and 0 skipped** in each project. The new `BrandingAssetsTest` confirms
that the shared resource is a readable 1024×1024 RGBA PNG with a transparent corner and that
the active loader's metadata points at it. The test locates this mod's metadata by its
`ymtrphone` ID, because dependency jars on Forge's test classpath include other
`fabric.mod.json` files.

The local cover `docs/assets/logo_nanobanana.png` is included only by README and is not in
either JAR. The provided `logo_python.png` artwork was moved unchanged to
`common/src/main/resources/assets/ymtrphone/textures/app/transit.png` (183280 bytes,
SHA-256 `d33a478bbf99d7204f82094b3ed02d2009f665fd000b6702240b98d89e96867d`). Both final
JARs contain exactly that image, at that path. MCPhone's existing `getIconTexture()` path
now resolves to the new artwork; `fabric.mod.json` uses it as `icon` and Forge's `mods.toml`
uses it as `logoFile`. The build consumes the PNG directly and needs no Python generation
step. The generator and superseded 32×32 placeholder were removed.

The two new artifacts are in `dist/` and listed in `dist/SHA256SUMS.txt`; the earlier
1.0.0 and 1.0.1 artifacts remain unchanged. An independent targeted check in
[`V1.0.2-LOGO-QA-REPORT.md`](../test-lab/2026-12-15-v102/V1.0.2-LOGO-QA-REPORT.md) records
the new artwork displayed by both clients (MCPhone's app grid and the loaders' mod UI) and
confirmed the package contents. It was a branding smoke, not a repeat of the full 1.0.1
functional checks recorded below and in
[`QA-2026-12-15-FIXES.md`](QA-2026-12-15-FIXES.md).

## 1.0.1 checks

Both loader projects pass the same 29 JUnit tests. The new cases cover:

- all eight protocol messages in both directions, including terminal arrival entries and
  online-train metadata;
- terminal arrivals, pass-through/non-serving stop skipping, current-stop and terminal
  handling, and omitting a train with no later boarding stop;
- clause-aware CJK wrapping, no orphan closing punctuation, complete planning summary
  fragments and the full train formation line;
- scroll-viewport clipping for hit regions and rejection of hit regions from before a
  layout-affecting change.

Both `fabric` and `forge` successfully ran `gradlew test build` against version 1.0.1. The
Forge channel now registers a concrete wrapper message and its handshake protocol is 2;
the payload of the wrapped messages is unchanged.

The independent in-game report of 1.0.0 is in
[`../test-lab/2026-12-15/QA-REPORT.md`](../test-lab/2026-12-15/QA-REPORT.md). The defect
analysis, changes and 1.0.1 in-game retest are tracked in
[`QA-2026-12-15-FIXES.md`](QA-2026-12-15-FIXES.md). The retest covered Forge's four
message types, balance read and a top-up, scroll/search, planning summary, plus Fabric
terminal arrivals, formation rows and the next boardable stop after the pass-through.

## Automated tests

Both loader projects run the same JUnit 5 suite:

- emerald package table and integer overflow arithmetic;
- ETA rounding;
- route planning: direct and transfer alternatives, reverse travel, loop wrapping,
  pass-through restrictions, connected-station transfers, trivial same-station trips and
  disconnected networks;
- every protocol envelope round-trips and consumes exactly its own bytes.

```
cd fabric && ./gradlew test build
cd ..\forge && ./gradlew test build
```

Both builds completed successfully. The final loader jars are small (no nested
MCPhone/YMTR code): only the add-on classes, SPI registration, icon, language files and
loader metadata are included.

Both builds also run `verifyDependencies`, which checks the pinned SHA-256 values for the
MCPhone and YMTR jars (and the local deobfuscation copies used by Forge). The manifest is
`libs/SHA256SUMS.txt`.

## Fabric dedicated server smoke

The 1.0.1 `fabric/gradlew runServer` loaded these 50 mods together:

- MCPhone 1.12.1;
- YMTR 1.20.1-3.6.7 (with Architectury API 9.2.14);
- `ymtrphone` 1.0.1;
- Fabric API 0.92.2+1.20.1 and Fabric Loader 0.16.14.

The final server reached `Done (4.178s)!` and kept running until it was stopped after
observation. MCPhone acknowledged its script host, architecture and capability
configuration; YMTR started its train simulation/dashboard. No add-on class failed to
load on the dedicated server. The development-only `runServer` classpath also explicitly
exposes MCPhone's nested Rhino runtime; ordinary installed mods get that nested jar from
Fabric Loader. The earlier 1.0.0 smoke also reached `Done (1.728s)!`.

## Still not covered

The 1.0.1 retest did not repeat O-01's zero-gap scroll/double-click timing; that path is
covered by pure hit-region tests only. The report's other P1 gaps (no YMTR, server without
the add-on, every train state, multiple trains and their sorting, disconnects/dimension
changes) and a full English/narrow-window UI pass remain unverified. A real ticket-gate
charge was not part of this targeted retest; balance used the same `mtr_balance` target.

A Forge development `runServer` was also attempted. It did not reach the add-on: the
external Architectury API 9.2.14 Forge jar failed its own `MixinFallingBlockEntity` shadow
field check under ForgeGradle's development runtime before add-on startup. That is a
development-runtime incompatibility in a dependency, not a failure produced by `ymtrphone`.
The Forge production artifact was built, reobfuscated and tested successfully, but a real
Forge client/server session was not available for an end-to-end check.
