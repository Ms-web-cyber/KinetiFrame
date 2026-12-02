# Story director: a deterministic planning layer for AI animation

## Context

KinetiFrame already renders actors, performances, camera moves and audio deterministically from
JSON documents. The AI Story Studio needs to turn a story into those documents without putting an
LLM, a network client or a TTS engine inside the renderer or the editor.

## Decision

Add a plain-Kotlin `:director` module that depends only on `:core`. It converts a screenplay-shaped
request into:

- `ActorManifest` + `ActorRevision` records with a `DrawnFigure` cast,
- `PerformanceDocument` records with pose keys, artwork keys, blinks and Hindi visemes,
- a renderer-neutral `Backdrop` description,
- `CameraShot` ranges that never overlap,
- a `ProjectSaveDocument` bundle ready to be written by `:studio`.

Providers (Gemini, ElevenLabs, OpenAI, Android TTS) are not part of this module. They produce the
same input types or consume the generated records through small interfaces in `:studio`/`:ai`.

## Why a separate module

The planning math is the part most likely to change and the easiest to test. Keeping it Android-free
lets `./gradlew :director:test` run in seconds and protects the saved formats from accidental
Android dependencies. It also prevents an LLM response from directly mutating a project: the
generated records pass through `core` validation first.

## Consequences

- The visual style is data (`StyleProfile`), not hard-coded drawing code.
- AI providers stay replaceable and optional; the offline demo path uses the same records.
- New modules need wiring in `settings.gradle.kts`, the architecture audit and `verify`.
- A new drawn cast still has to be authored in code for now; AI image parts arrive later as
  another `CharacterDesign` source, not as a different renderer.
