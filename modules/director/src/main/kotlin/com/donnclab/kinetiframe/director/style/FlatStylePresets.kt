// SPDX-License-Identifier: Apache-2.0
package com.donnclab.kinetiframe.director.style

/** Built-in looks. These are deliberately data, not drawing code: a reference analysis can fill
 *  the same model later, and an episode can be re-generated in another look without a new renderer. */
object FlatStylePresets {
    const val FLIPACLIP_FLAT_ID = "flipaclip-flat"
    const val PASTEL_PAPER_ID = "pastel-paper"
    const val BOLD_COMIC_ID = "bold-comic"
    const val MONO_INK_ID = "mono-ink"
    const val TOON_COMEDY_ID = "toon-comedy"

    val FlipaClipFlat = StyleProfile(
        id = FLIPACLIP_FLAT_ID,
        displayName = "FlipaClip Flat",
        lineWidth = 5.4f,
        paper = "#FFF8EE",
        motion = MotionStyle.SMOOTH,
        backgroundComplexity = 0.55f,
        palettes = listOf(
            CharacterPalette(
                skin = "#F2B98A",
                skinShadow = "#D99466",
                hair = "#33221D",
                hairShadow = "#1D1210",
                top = "#EF6F53",
                topShadow = "#C94F39",
                bottom = "#2F6E8F",
                bottomShadow = "#1F4C66",
                shoe = "#5A3B2E",
                accent = "#F2C14E",
                ink = "#171114",
                mouth = "#B9424B",
                tongue = "#F58F86",
            ),
            CharacterPalette(
                skin = "#8E5A3C",
                skinShadow = "#6E3F28",
                hair = "#141214",
                hairShadow = "#08080A",
                top = "#2CA6A4",
                topShadow = "#1C7977",
                bottom = "#F2A93B",
                bottomShadow = "#C98022",
                shoe = "#2B2B32",
                accent = "#F4E3C1",
                ink = "#151014",
                mouth = "#8E3038",
                tongue = "#E97F78",
            ),
            CharacterPalette(
                skin = "#F6C9A0",
                skinShadow = "#DDA377",
                hair = "#7B4A2B",
                hairShadow = "#56301A",
                top = "#7A6BD6",
                topShadow = "#5749A6",
                bottom = "#3F4750",
                bottomShadow = "#292F36",
                shoe = "#8C4A3C",
                accent = "#9FE0C0",
                ink = "#17131A",
                mouth = "#A84550",
                tongue = "#F09A90",
            ),
        ),
        backdrop = BackdropPalette(
            skyTop = "#9FD8F5",
            skyBottom = "#F7D9A8",
            ground = "#8FCB72",
            groundShadow = "#6DAE59",
            distant = "#7FB7A8",
            distantShadow = "#5D927F",
            sun = "#FFE28A",
            cloud = "#FFFDF6",
            accent = "#E2604C",
            tree = "#4F8F4A",
            treeShadow = "#3C7038",
            path = "#E8CFA0",
            pathShadow = "#CDAF7C",
        ),
    )

    val PastelPaper = FlipaClipFlat.copy(
        id = PASTEL_PAPER_ID,
        displayName = "Pastel Paper",
        lineWidth = 4.2f,
        paper = "#FFFBF2",
        backgroundComplexity = 0.35f,
        backdrop = BackdropPalette(
            skyTop = "#D8C9F2",
            skyBottom = "#FBE1D0",
            ground = "#BFD8B8",
            groundShadow = "#98BA96",
            distant = "#B0A7CF",
            distantShadow = "#8D83B2",
            sun = "#FFD8A8",
            cloud = "#FFF9F2",
            accent = "#C97B8B",
            tree = "#8FB58A",
            treeShadow = "#6E9A6C",
            path = "#F3E4C8",
            pathShadow = "#DCCBA9",
        ),
    )

    val BoldComic = FlipaClipFlat.copy(
        id = BOLD_COMIC_ID,
        displayName = "Bold Comic",
        lineWidth = 7.2f,
        paper = "#FFF4DD",
        motion = MotionStyle.SNAPPY,
        backgroundComplexity = 0.7f,
        backdrop = BackdropPalette(
            skyTop = "#FFCC4D",
            skyBottom = "#FF8A5C",
            ground = "#4E8A55",
            groundShadow = "#35683D",
            distant = "#3E6E86",
            distantShadow = "#295064",
            sun = "#FFF1A8",
            cloud = "#FFF8E7",
            accent = "#D63C3C",
            tree = "#2E6B3C",
            treeShadow = "#1F4E2B",
            path = "#E2B96A",
            pathShadow = "#C49A4C",
        ),
    )

    val MonoInk = FlipaClipFlat.copy(
        id = MONO_INK_ID,
        displayName = "Mono Ink",
        lineWidth = 6f,
        paper = "#F4F0E8",
        backgroundComplexity = 0.2f,
        palettes = FlipaClipFlat.palettes.map { palette ->
            palette.copy(
                skin = "#D8D2C8",
                skinShadow = "#B8B0A4",
                hair = "#2A2826",
                hairShadow = "#141312",
                top = "#9A958C",
                topShadow = "#757068",
                bottom = "#5E5A54",
                bottomShadow = "#403D39",
                shoe = "#2F2C29",
                accent = "#C9B458",
                ink = "#121110",
                mouth = "#6A3B3D",
                tongue = "#B9827E",
            )
        },
        backdrop = BackdropPalette(
            skyTop = "#E9E4DA",
            skyBottom = "#F7F3EA",
            ground = "#C7C1B5",
            groundShadow = "#A8A195",
            distant = "#B5AFA4",
            distantShadow = "#918A7F",
            sun = "#E6D9B8",
            cloud = "#FFFDF8",
            accent = "#675F55",
            tree = "#A9A398",
            treeShadow = "#867F74",
            path = "#D8D1C4",
            pathShadow = "#BDB5A6",
        ),
    )

    /**
     * Flat Indian family-comedy look: big heads, thick clean lines, saturated clothes and a warm
     * street backdrop. The cast that goes with it lives in `ToonComedyCast`.
     */
    val ToonComedy = FlipaClipFlat.copy(
        id = TOON_COMEDY_ID,
        displayName = "Toon Comedy",
        lineWidth = 6.4f,
        paper = "#FFF9EF",
        motion = MotionStyle.SNAPPY,
        backgroundComplexity = 0.62f,
        palettes = listOf(
            CharacterPalette(
                skin = "#F0B98A",
                skinShadow = "#D99466",
                hair = "#241A17",
                hairShadow = "#120D0B",
                top = "#E85D4A",
                topShadow = "#B84232",
                bottom = "#F2E3C8",
                bottomShadow = "#D1BE9C",
                shoe = "#4A3328",
                accent = "#F2C14E",
                ink = "#171114",
                mouth = "#B9424B",
                tongue = "#F58F86",
            ),
            CharacterPalette(
                skin = "#C98A5E",
                skinShadow = "#A66C45",
                hair = "#1A1212",
                hairShadow = "#0B0808",
                top = "#2C9C8F",
                topShadow = "#1D746A",
                bottom = "#D94F70",
                bottomShadow = "#A83450",
                shoe = "#6B3B2E",
                accent = "#F2C14E",
                ink = "#151014",
                mouth = "#8E3038",
                tongue = "#E97F78",
            ),
            CharacterPalette(
                skin = "#F6C9A0",
                skinShadow = "#DDA377",
                hair = "#3B2418",
                hairShadow = "#24140C",
                top = "#F2A93B",
                topShadow = "#C98022",
                bottom = "#3F6FB5",
                bottomShadow = "#2A4D80",
                shoe = "#E8E2D6",
                accent = "#E85D4A",
                ink = "#17131A",
                mouth = "#A84550",
                tongue = "#F09A90",
            ),
            CharacterPalette(
                skin = "#D8A47A",
                skinShadow = "#B8845C",
                hair = "#B8B0A6",
                hairShadow = "#8C857C",
                top = "#7A6BD6",
                topShadow = "#5749A6",
                bottom = "#F2E3C8",
                bottomShadow = "#D1BE9C",
                shoe = "#5A3B2E",
                accent = "#9FE0C0",
                ink = "#17131A",
                mouth = "#A84550",
                tongue = "#F09A90",
            ),
        ),
        backdrop = BackdropPalette(
            skyTop = "#FFD36E",
            skyBottom = "#FF9F68",
            ground = "#7FCB6A",
            groundShadow = "#5FA84E",
            distant = "#5A9F9A",
            distantShadow = "#3F7C77",
            sun = "#FFF3B0",
            cloud = "#FFFDF6",
            accent = "#D94F70",
            tree = "#3E7D45",
            treeShadow = "#2A5B31",
            path = "#E8CFA0",
            pathShadow = "#CDAF7C",
        ),
    )

    val all: List<StyleProfile> = listOf(FlipaClipFlat, PastelPaper, BoldComic, MonoInk, ToonComedy)

    fun byId(id: String): StyleProfile = all.firstOrNull { it.id == id } ?: FlipaClipFlat
}
