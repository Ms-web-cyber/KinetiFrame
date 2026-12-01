# AI module

Pure Kotlin clients for the studio's cloud brains and voices. The module speaks HTTP, validates
what comes back, and returns `:director` records or playable WAV bytes. It never opens a screen,
writes a project file or touches Android graphics.

## What it owns

- `net`: the single `AiHttp` seam plus a `HttpURLConnection` implementation. Tests replace it with
  a stub, so every provider is testable without a phone or a live key.
- `gemini`: story/screenplay writing, reference-image style reading, a still-image painter and the
  Gemini TTS preview. Story timing is normalised here; the model never decides frame counts.
- `voice`: ElevenLabs (primary), OpenAI and Gemini voice renderers, plus the WAV wrapper that turns
  their PCM into a file the editor can measure and play.
- `AiCredentials` / `AiCredentialStore`: the provider keys as one value. The app stores them with an
  Android Keystore key; this module only sees the interface.

## What it must not own

Android types, Compose, the file store, project assembly and TTS engine lifecycle. `:studio` routes
rendered bytes into files and falls back to the device voice; `app` wires the container.

## Failure style

Bad model output becomes an `AiProviderException` with the provider, an optional status code and a
short message a person can act on. Errors never include a request body or an API key.
