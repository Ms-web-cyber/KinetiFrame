# KinetiFrame

KinetiFrame is an **offline-first Android animation studio** (frame-by-frame + actor/rig animation) extended into an **AI Story Studio** and an **AI Agent**.

It lets you:
- Draw and animate frame-by-frame with layers, brushes, onion skinning and undo.
- Build rigged actors, poses and performances.
- Import audio/video, add camera moves, and export MP4.
- Use an **AI Story Studio** to turn a Hindi story into an editable `.kframe` project with per-character Hindi voices.
- Use an **AI Agent** (auto + manual) that can draw, add voice, learn/evolve taste, watch a reference video and generate an episode.

## AI Story Studio
- Input: Hindi/Hinglish story (or offline demo).
- AI plans screenplay, casts characters, generates vector characters + backdrops.
- Voices: ElevenLabs (primary), Gemini/OpenAI, device TTS fallback.
- Style learning from a reference photo or video keyframe.
- Taste memory persists across sessions (no on-device training).

## AI Agent (in Story Studio)
- **Agent mode** toggle in the Story Studio screen.
- **Auto Run** (hybrid: auto + manual override) with pause/resume/stop.
- Function buttons: **Step Next**, **Draw Now**, **Voice Now**, **Evolve Taste**, **Watch Video**, **Open Project**, **Good/Needs work** feedback.
- Watches a local video, extracts keyframes + coarse motion energy, and learns style.
- Versioned taste/policy evolution with feedback loop.
- Generated voice can be attached to an existing project.

## Modes
- Reference video: `STYLE_ONLY`, `STORY_AND_STYLE`, `FULL_CONVERSION` (experimental).
- Character look: `STYLE_INSPIRED`, `EXACT_COPY` (experimental).
- Art: `VECTOR`, `AI_ART` (experimental, falls back to vector).

## Modules
`core`, `engine`, `data`, `media`, `actors`, `director`, `ai`, `studio`, `presentation`, `designsystem`, `app`.

## Build
- Android Studio / Gradle. Java 21 recommended in this environment.
- Run: `./gradlew verify`

## License
Apache-2.0. See `LICENSE`.