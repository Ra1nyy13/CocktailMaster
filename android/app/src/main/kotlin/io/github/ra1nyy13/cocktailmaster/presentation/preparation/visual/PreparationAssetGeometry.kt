package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

/** Опоры и маски из утверждённого экспорта Figma. Источник — docs/design/preparation/geometry.json. */
internal object PreparationAssetGeometry {
    val jigger =
        AssetGeometry(
            240f,
            316f,
            SceneBounds(7.4f, 4.4f, 233.6f, 309.4f),
            mapOf(
                "pivot" to ScenePoint(120f, 145f),
                "pour_left" to ScenePoint(25f, 42f),
                "pour_right" to ScenePoint(220f, 41f),
                "base" to ScenePoint(122f, 307f),
                "bowl_center" to ScenePoint(119f, 42f),
            ),
            mapOf(
                "Jigger_ContentMask" to
                    "M28 37 C42 23 76 16 111 16 C153 15 198 24 215 35 Q223 41 213 51 C193 62 151 66 111 " +
                    "65 C71 64 37 56 29 46 Q25 41 28 37Z",
            ),
        )

    val glass =
        AssetGeometry(
            300f,
            232f,
            SceneBounds(18.8f, 9.6f, 281.2f, 227.2f),
            mapOf(
                "rim_left" to ScenePoint(34f, 47f),
                "rim_right" to ScenePoint(266f, 47f),
                "opening_center" to ScenePoint(151f, 41f),
                "interior_floor" to ScenePoint(150f, 203f),
                "base" to ScenePoint(150f, 225f),
                "max_fill_line_left" to ScenePoint(38f, 69f),
                "max_fill_line_right" to ScenePoint(262f, 69f),
            ),
            mapOf(
                "Glass_ContentMask" to
                    "M28 40 C33 28 76 21 143 20 C202 19 258 27 272 40 C270 87 257 151 246 191 Q244 200 " +
                    "227 204 C187 212 111 212 75 204 Q58 202 55 191 C43 155 32 86 28 40Z",
                "Glass_Opening" to
                    "M28 40 C34 28 77 20 145 20 C204 20 259 27 272 40 C264 51 208 60 147 60 C86 60 41 51 " +
                    "28 40Z",
            ),
        )

    val teaspoon =
        AssetGeometry(
            314f,
            118f,
            SceneBounds(6.0f, 22.0f, 308.0f, 101.0f),
            mapOf(
                "pivot" to ScenePoint(162f, 63f),
                "pour_edge" to ScenePoint(299f, 59f),
                "bowl_center" to ScenePoint(249f, 59f),
            ),
            mapOf(
                "Teaspoon_ContentMask" to
                    "M193 57 C203 39 223 31 253 30 C281 29 300 40 300 56 C299 71 282 86 257 90 C230 93 " +
                    "201 82 193 69 Q190 63 193 57Z",
            ),
        )

    val barSpoon =
        AssetGeometry(
            126f,
            371f,
            SceneBounds(12.6f, 4.6f, 114.2f, 364.8f),
            mapOf(
                "bowl_center" to ScenePoint(36f, 330f),
                "handle_top" to ScenePoint(98f, 9f),
            ),
            mapOf(
                "BarSpoon_Bowl" to
                    "M45 298 C55 299 57 315 54 329 C50 344 40 358 30 357 C21 356 17 345 21 330 C24 313 " +
                    "35 301 45 298Z",
            ),
        )

    val muddler =
        AssetGeometry(
            134f,
            328f,
            SceneBounds(13.8f, 4.0f, 115.6f, 323.4f),
            mapOf(
                "contact" to ScenePoint(66f, 319f),
                "grip" to ScenePoint(66f, 63f),
                "pivot" to ScenePoint(67f, 156f),
            ),
            mapOf(
                "Muddler_ContactFace" to
                    "M22 301 C35 294 51 293 68 294 C91 294 106 297 109 302 C110 308 90 316 67 317 C47 " +
                    "317 26 313 22 307Z",
            ),
        )

    val knife =
        AssetGeometry(
            338f,
            114f,
            SceneBounds(5.0f, 19.0f, 331.8f, 93.2f),
            mapOf(
                "pivot" to ScenePoint(123f, 64f),
                "cutting_heel" to ScenePoint(134f, 86f),
                "cutting_edge" to ScenePoint(219f, 79f),
                "tip" to ScenePoint(327f, 25f),
            ),
            mapOf(
                "Knife_CuttingEdge" to "M126 88 C177 89 226 80 265 68 C289 60 317 44 327 25",
            ),
        )

    val cuttingBoard =
        AssetGeometry(
            334f,
            219f,
            SceneBounds(5.4f, 9.8f, 328.2f, 205.4f),
            mapOf(
                "base" to ScenePoint(169f, 201f),
                "work_center" to ScenePoint(157f, 100f),
                "work_front_left" to ScenePoint(40f, 153f),
                "work_front_right" to ScenePoint(279f, 150f),
            ),
            mapOf(
                "Board_WorkArea" to
                    "M38 52 C66 42 107 39 151 37 L238 31 Q260 36 269 53 L289 134 Q288 151 270 155 C213 " +
                    "164 100 173 42 156 Q29 150 29 136Z",
            ),
        )

    val preparationBowl =
        AssetGeometry(
            258f,
            163f,
            SceneBounds(9.4f, 5.8f, 248.2f, 159.0f),
            mapOf(
                "opening_center" to ScenePoint(127f, 53f),
                "lip_left" to ScenePoint(23f, 54f),
                "lip_right" to ScenePoint(235f, 54f),
                "interior_floor" to ScenePoint(128f, 84f),
                "base" to ScenePoint(129f, 155f),
            ),
            mapOf(
                "Bowl_ContentMask" to
                    "M22 48 C35 29 72 18 116 18 C162 16 217 27 234 44 Q242 52 234 61 C221 76 174 86 128 " +
                    "85 C77 84 29 71 22 61 Q19 55 22 48Z",
            ),
        )
}
