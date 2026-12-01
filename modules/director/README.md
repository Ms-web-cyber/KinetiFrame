# Story director module

The `director` module turns a story into KinetiFrame's own editable records: a flat vector cast,
performances, a backdrop description and a camera plan. It is plain Kotlin and depends only on
`core`, so the whole planning step runs in host tests without Android, files or network access.

The module is deliberately **not** an AI client. Text, image and voice providers live above it, in
the Android-only `:ai` layer, and hand their results in as ordinary data. This keeps the generated
project deterministic: the same story, style and seed always produce the same rig and performance.

## What it owns

- `story`: the screenplay-shaped input the AI brain fills, plus Hindi dialogue cues.
- `style`: palette, line and proportion presets such as the flat FlipaClip-like look.
- `character`: `DrawnFigure` and `SceneGraph` construction for a flat 2D cast.
- `acting`: idle, gesture, blink and Hindi viseme timing, rendered as pose and artwork keys.
- `backdrop`: a renderer-neutral description of a flat background.
- `camera`: shot planning that respects KinetiFrame's non-overlapping camera ranges.
- `episode`: the complete bundle the installer writes to a project and actor library.

## What it must not own

Android types, Compose, storage, network clients, TTS engines or anything that writes files.
Those belong to `:studio` (assembly and painting), `:ai` (providers) and `app` (wiring).

See [the architecture note](../architecture/decisions/story-director.md).
