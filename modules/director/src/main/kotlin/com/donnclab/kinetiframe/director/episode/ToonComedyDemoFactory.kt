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
import com.donnclab.kinetiframe.director.style.FlatStylePresets

/**
 * A 16-second offline family comedy for the Toon Comedy pack: Papa loses the TV remote, Chhotu
 * acts innocent, Mummy loses her patience and Dadi reveals where the remote was all along.
 *
 * The cast IDs are ordinary screenplay IDs; the Toon Comedy style maps their roles to the
 * ready-made Papa, Mummy, Chhotu and Dadi designs. No network or API key is needed.
 */
object ToonComedyDemoFactory : OfflineDemo {
    const val PROJECT_ID = "story-toon-comedy-remote"
    const val TOTAL_FRAMES = 195
    private const val DEMO_TITLE = "Remote ki Khoj"

    override val request: StoryRequest = StoryRequest(
        title = DEMO_TITLE,
        logline = "Papa TV ka remote dhoondh rahe hain, Chhotu innocent banta hai, Mummy gussa hoti hai — " +
            "aur Dadi ke paas jawab hai.",
        language = StoryLanguage.HINDI,
        targetSeconds = 16,
        fps = 12,
        stage = StageDimensions(1280, 720),
        styleId = FlatStylePresets.TOON_COMEDY_ID,
        cast = listOf(
            CharacterBrief(
                id = "papa",
                displayName = "Papa",
                role = "papa, father, remote dhoondhne wala",
                ageHint = 42,
                personality = "TV ka shaukeen, thoda gussa",
            ),
            CharacterBrief(
                id = "mummy",
                displayName = "Mummy",
                role = "mummy, mother, ghar ki sultan",
                ageHint = 38,
                personality = "strict, loving",
            ),
            CharacterBrief(
                id = "chhotu",
                displayName = "Chhotu",
                role = "beta, school child, shaitaan",
                ageHint = 9,
                personality = "innocent dikhne wala, shararti",
            ),
            CharacterBrief(
                id = "dadi",
                displayName = "Dadi",
                role = "dadi, grandmother",
                ageHint = 68,
                personality = "calm, chashma pehne wali",
            ),
        ),
    )

    override val screenplay: Screenplay = Screenplay(
        title = request.title,
        logline = request.logline,
        scenes = listOf(
            ScreenplayScene(
                heading = "SCENE 1 — GHAR KA HALL, SHAAM",
                location = "Ghar ka hall",
                timeOfDay = "Shaam",
                shots = listOf(
                    ScreenplayShot(
                        id = "shot-1",
                        action = "Papa sofa ke cushions utha kar remote dhoondh rahe hain.",
                        camera = "PUSH_IN",
                        durationSeconds = 3.75f,
                        dialogue = listOf(
                            cue(
                                characterId = "papa",
                                text = "अरे, रिमोट फिर कहाँ गया?",
                                emotion = Emotion.ANGRY,
                                startMicros = 600_000L,
                            ),
                        ),
                    ),
                    ScreenplayShot(
                        id = "shot-2",
                        action = "Chhotu sofa ke peeche se muskura kar jhaankta hai.",
                        camera = "PAN",
                        durationSeconds = 3.25f,
                        dialogue = listOf(
                            cue(
                                characterId = "chhotu",
                                text = "मैंने तो देखा ही नहीं!",
                                emotion = Emotion.HAPPY,
                                startMicros = 500_000L,
                            ),
                        ),
                    ),
                ),
            ),
            ScreenplayScene(
                heading = "SCENE 2 — WAHI HALL, THODI DER BAAD",
                location = "Ghar ka hall",
                timeOfDay = "Shaam",
                shots = listOf(
                    ScreenplayShot(
                        id = "shot-3",
                        action = "Mummy kitchen se chamach le kar aati hain.",
                        camera = "HANDHELD",
                        durationSeconds = 5.25f,
                        dialogue = listOf(
                            cue(
                                characterId = "mummy",
                                text = "तुम दोनों के बिना घर में शांति नहीं!",
                                emotion = Emotion.ANGRY,
                                startMicros = 500_000L,
                            ),
                        ),
                    ),
                    ScreenplayShot(
                        id = "shot-4",
                        action = "Dadi takiya uthaati hain; remote uske neeche se nikalta hai.",
                        camera = "PULL_OUT",
                        durationSeconds = 4f,
                        dialogue = listOf(
                            cue(
                                characterId = "dadi",
                                text = "ये रहा! मैं इसी पर बैठी थी।",
                                emotion = Emotion.HAPPY,
                                startMicros = 600_000L,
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
    ): EpisodePlan = EpisodeComposer.compose(
        request = request,
        screenplay = screenplay,
        projectId = projectId,
        style = FlatStylePresets.ToonComedy,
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

    private fun cue(
        characterId: String,
        text: String,
        emotion: Emotion,
        startMicros: Long,
    ) = DialogueCue(
        characterId = characterId,
        text = text,
        startMicros = startMicros,
        durationMicros = SpeechTiming.estimate(text),
        emotion = emotion,
    )
}
