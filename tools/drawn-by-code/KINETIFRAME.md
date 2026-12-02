# drawn-by-code inside KinetiFrame

This folder is a **desktop-only animation toolchain**, copied from
[`drawn-by-code`](https://github.com/illodev/drawn-by-code) (MIT). It is not part of the
Android build: nothing under `tools/` is included by Gradle, and the app never loads these
JavaScript files at runtime.

## Why it is here

`drawn-by-code` draws every frame of a video with JavaScript on a `<canvas>` and renders the
frames to MP4 with Chromium + ffmpeg. KinetiFrame is an offline-first Android editor with a
data-driven renderer, so the two engines are intentionally separate:

- KinetiFrame = interactive editing, rigs, frame-by-frame drawing, `.kframe` projects and
  on-device MP4 export.
- drawn-by-code = desktop reference/rendering bench for flat 2D, paper-cutout, risograph,
  comic, skate-toon and other code-drawn looks.

Use drawn-by-code when you want a style test, a reference clip or a finished desktop render
that KinetiFrame can learn from (style card, palette, keyframes) or bundle as an asset.

## What was copied

`engine/`, `styles/`, `fonts/`, `assets/`, `site/`, `.claude/`, `references/` and the
top-level project files. The 485 MB `sandbox/` render archive was **not** copied; add an
experiment only when you need it.

## Run it (desktop)

Requirements: Node 20+, Chrome/Chromium and ffmpeg. On a desktop:

```bash
cd tools/drawn-by-code
npm install
npm run preview                 # http://127.0.0.1:5173
node engine/new.mjs my-test --style paper-cutout --duration 5
node engine/render.mjs sandbox/my-test/scene.js --size 1920
```

The engine writes frames to `out/` and the MP4 to the experiment's `render/` folder.

## Using a render in KinetiFrame

1. Render a short style test (5–10 s) in the look you want.
2. Pick one clean keyframe and import it in Story Studio's reference-style flow, or read the
   palette by hand into a `StyleProfile`.
3. Keep the generated clip as a style reference, not as app content: KinetiFrame still
   authors its own actors, rigs and `.kframe` project.

## Licenses

- drawn-by-code: MIT (`LICENSE`).
- Fonts: SIL OFL 1.1 (`fonts/OFL-*.txt`).
- `assets/sfx/` was generated with ElevenLabs; commercial use needs a paid ElevenLabs plan.
- KinetiFrame remains Apache-2.0. Keep this notice with the copied files.
