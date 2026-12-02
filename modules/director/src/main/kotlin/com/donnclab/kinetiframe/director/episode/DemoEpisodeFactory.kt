// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.episode

import com.donnclab.kinetiframe.core.document.ProjectSaveDocument
import com.donnclab.kinetiframe.core.document.StageDimensions
import com.donnclab.kinetiframe.director.acting.SpeechTiming
import com.donnclab.kinetiframe.director.story.CharacterBrief
import com.donnclab.kinetiframe.director.story.DialogueCue
import com.donnclab.kinetiframe.director.story.Emotion
import com.donnclab.kinetiframe.director.story.Screenplay
import com.donnclab.kinetiframe.director.story.ScreenplayScene
import com.donnclab.kinetiframe.director.story.ScreenplayShot
import com.donnclab.kinetiframe.director.story.StoryLanguage
import com.donnclab.kinetiframe.director.story.StoryRequest
import com.donnclab.kinetiframe.director.story.VoiceProfile
import com.donnclab.kinetiframe.director.story.VoiceProvider
import com.donnclab.kinetiframe.director.style.FlatStylePresets

/**
 * A complete, offline episode the app can generate without any network or API key. It exercises
 * the same path a Gemini-written screenplay takes: casting, distinct Hindi voices, acting,
 * backdrop, camera and export-ready project document.
 */
object DemoEpisodeFactory : OfflineDemo {
    const val PROJECT_ID = "story-sooraj-ki-chitthi"
    const val TOTAL_FRAMES = 288
    private const val DEMO_TITLE = "Sooraj ki Chitthi"

    override val request: StoryRequest = StoryRequest(
        title = DEMO_TITLE,
        logline = "Ek chhoti bachchi apne papa se poochti hai ki sooraj roz chhup kyun jaata hai.",
        language = StoryLanguage.HINDI,
        targetSeconds = 24,
        fps = 12,
        stage = StageDimensions(1280, 720),
        styleId = FlatStylePresets.FLIPACLIP_FLAT_ID,
        cast = listOf(
            CharacterBrief(
                id = "mira",
                displayName = "Meera",
                role = "beti, curious child",
                ageHint = 8,
                personality = "curious, bubbly, sawaal poochhne wali",
                voice = VoiceProfile(
                    provider = VoiceProvider.DEVICE,
                    pitch = 1.32f,
                    rate = 1.05f,
                    style = "young-girl",
                ),
            ),
            CharacterBrief(
                id = "arjun",
                displayName = "Arjun",
                role = "papa, gentle father",
                ageHint = 38,
                personality = "calm, warm, loving",
                voice = VoiceProfile(
                    provider = VoiceProvider.DEVICE,
                    pitch = 0.82f,
                    rate = 0.94f,
                    style = "warm-father",
                ),
            ),
        ),
    )

    override val screenplay: Screenplay = Screenplay(
        title = request.title,
        logline = request.logline,
        scenes = listOf(
            ScreenplayScene(
                heading = "SCENE 1 — AANGAN, SHAAM",
                location = "Ghar ka aangan",
                timeOfDay = "Shaam",
                shots = listOf(
                    ScreenplayShot(
                        id = "shot-1",
                        action = "Meera aasman ki taraf dekhti hai. Sooraj dheere dheere neeche ja raha hai.",
                        camera = "PUSH_IN",
                        durationSeconds = 5.0f,
                        dialogue = listOf(
                            DialogueCue(
                                characterId = "mira",
                                text = "पापा, सूरज रोज़ छुप क्यों जाता है?",
                                startMicros = 800_000L,
                                durationMicros = SpeechTiming.estimate("पापा, सूरज रोज़ छुप क्यों जाता है?"),
                                emotion = Emotion.THOUGHTFUL,
                            ),
                        ),
                    ),
                    ScreenplayShot(
                        id = "shot-2",
                        action = "Arjun paas aata hai aur Meera ke sar par haath rakhta hai.",
                        camera = "PAN",
                        durationSeconds = 7.5f,
                        dialogue = listOf(
                            DialogueCue(
                                characterId = "arjun",
                                text = "बेटा, सूरज दिन भर रोशनी देता है, इसलिए थक कर सो जाता है।",
                                startMicros = 700_000L,
                                durationMicros = SpeechTiming.estimate(
                                    "बेटा, सूरज दिन भर रोशनी देता है, इसलिए थक कर सो जाता है।",
                                ),
                                emotion = Emotion.CALM,
                            ),
                        ),
                    ),
                ),
            ),
            ScreenplayScene(
                heading = "SCENE 2 — WAHI AANGAN, RAAT",
                location = "Ghar ka aangan",
                timeOfDay = "Raat",
                shots = listOf(
                    ScreenplayShot(
                        id = "shot-3",
                        action = "Meera neeli shaam mein chaand ko dekhti hai.",
                        camera = "PULL_OUT",
                        durationSeconds = 4.5f,
                        dialogue = listOf(
                            DialogueCue(
                                characterId = "mira",
                                text = "तो चाँद भी थक जाएगा?",
                                startMicros = 800_000L,
                                durationMicros = SpeechTiming.estimate("तो चाँद भी थक जाएगा?"),
                                emotion = Emotion.SURPRISED,
                            ),
                        ),
                    ),
                    ScreenplayShot(
                        id = "shot-4",
                        action = "Arjun hansta hai. Aasman par pehla taara chamakta hai.",
                        camera = "HANDHELD",
                        durationSeconds = 7.0f,
                        dialogue = listOf(
                            DialogueCue(
                                characterId = "arjun",
                                text = "हाँ बेटा। इसलिए सुबह सूरज ताज़ा हो कर वापस आता है।",
                                startMicros = 700_000L,
                                durationMicros = SpeechTiming.estimate(
                                    "हाँ बेटा। इसलिए सुबह सूरज ताज़ा हो कर वापस आता है।",
                                ),
                                emotion = Emotion.HAPPY,
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )

    fun plan(
        seed: Int = 1,
        nowEpochMs: Long = 0L,
        projectId: String = PROJECT_ID,
        styleId: String = request.styleId,
    ): EpisodePlan = EpisodeComposer.compose(
        request = request,
        screenplay = screenplay,
        projectId = projectId,
        style = FlatStylePresets.byId(styleId),
        seed = seed,
        nowEpochMs = nowEpochMs,
    )

    /** A document with placeholder file paths, for tests and previews that never touch disk. */
    fun document(seed: Int = 1): ProjectSaveDocument {
        val plan = plan(seed)
        return ProjectAssembler.assemble(
            plan = plan,
            backdropSourcePath = "/preview/backdrop.png",
            voiceSourcePaths = plan.voices.associate { it.clipId to "/preview/${it.clipId}.wav" },
        ).document
    }
}
