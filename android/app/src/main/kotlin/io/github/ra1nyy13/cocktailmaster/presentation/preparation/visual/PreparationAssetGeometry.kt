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

    val shakerBody =
        AssetGeometry(
            240f,
            316f,
            SceneBounds(22.0f, 89.0f, 218.0f, 304.0f),
            mapOf(
                "base" to ScenePoint(120f, 302f),
                "opening_center" to ScenePoint(120f, 117f),
                "lid_seat" to ScenePoint(120f, 117f),
                "cap_seat" to ScenePoint(120f, 46f),
                "rim_left" to ScenePoint(31f, 117f),
                "rim_right" to ScenePoint(209f, 117f),
                "interior_floor" to ScenePoint(120f, 293f),
                "max_fill_line_left" to ScenePoint(42f, 141f),
                "max_fill_line_right" to ScenePoint(198f, 141f),
            ),
            mapOf(
                "opening" to
                    "M31 117 C31 106 68 97 120 97 C171 97 209 106 209 116 C209 128 169 138 121 138 C74 " +
                    "138 32 130 31 117 Z",
                "contents" to
                    "M31 117 C32 130 74 138 121 138 C169 138 209 128 209 116 C201 163 191 233 181 277 " +
                    "C176 287 148 293 120 293 C94 293 66 288 59 278 C47 230 37 175 31 117 Z",
            ),
        )

    val shakerLid =
        AssetGeometry(
            240f,
            316f,
            SceneBounds(24.0f, 35.5f, 216.0f, 140.0f),
            mapOf(
                "lid_seat" to ScenePoint(120f, 117f),
            ),
        )

    val shakerCap =
        AssetGeometry(
            240f,
            316f,
            SceneBounds(84.0f, 11.0f, 158.0f, 60.0f),
            mapOf(
                "cap_seat" to ScenePoint(120f, 46f),
            ),
        )

    // Источник опор новых продуктов — docs/design/preparation/practice22/geometry.json.
    val ingredientIce =
        AssetGeometry(
            192f,
            154f,
            SceneBounds(21.5f, 19.5f, 175.5f, 153.0f),
            mapOf(
                "base" to ScenePoint(127f, 152.5f),
                "transfer_center" to ScenePoint(98.5f, 86f),
            ),
        )

    val ingredientIceCube =
        AssetGeometry(
            112f,
            112f,
            SceneBounds(9.0f, 8.5f, 103.0f, 108.0f),
            mapOf(
                "base" to ScenePoint(50.5f, 107f),
                "transfer_center" to ScenePoint(56f, 58f),
            ),
        )

    val ingredientCola =
        AssetGeometry(
            176f,
            260f,
            SceneBounds(27.0f, 5.0f, 147.0f, 255.0f),
            mapOf(
                "base" to ScenePoint(88f, 254f),
                "pour_left" to ScenePoint(62f, 16f),
                "pour_right" to ScenePoint(115f, 16f),
                "neck_center" to ScenePoint(88.5f, 12f),
            ),
        )

    val ingredientSprite =
        AssetGeometry(
            176f,
            260f,
            SceneBounds(25.0f, 4.0f, 151.0f, 255.0f),
            mapOf(
                "base" to ScenePoint(88f, 254f),
                "pour_left" to ScenePoint(64f, 13f),
                "pour_right" to ScenePoint(112f, 13f),
                "neck_center" to ScenePoint(88f, 10f),
            ),
        )

    val ingredientBottleLight =
        AssetGeometry(
            176f,
            260f,
            SceneBounds(23.0f, 6.0f, 153.0f, 253.0f),
            mapOf(
                "base" to ScenePoint(88f, 251f),
            ),
        )

    val ingredientBottleDark =
        AssetGeometry(
            176f,
            260f,
            SceneBounds(14.0f, 16.0f, 160.0f, 254.0f),
            mapOf(
                "base" to ScenePoint(88f, 252f),
            ),
        )

    val ingredientCitrus =
        AssetGeometry(
            192f,
            164f,
            SceneBounds(20.0f, 27.0f, 178.5f, 154.5f),
            mapOf(
                "base" to ScenePoint(93f, 151f),
            ),
        )

    val ingredientCitrusWedge =
        AssetGeometry(
            192f,
            164f,
            SceneBounds(17.0f, 11.0f, 182.0f, 156.5f),
            mapOf(
                "base" to ScenePoint(102f, 155f),
            ),
        )

    val ingredientMint =
        AssetGeometry(
            192f,
            164f,
            SceneBounds(21.0f, 13.0f, 173.0f, 152.0f),
            mapOf(
                "base" to ScenePoint(93f, 148f),
            ),
        )

    val ingredientSugar =
        AssetGeometry(
            182f,
            206f,
            SceneBounds(24.0f, 51.0f, 156.5f, 197.0f),
            mapOf(
                "base" to ScenePoint(92f, 195f),
            ),
        )

    val ingredientUnknown =
        AssetGeometry(
            182f,
            206f,
            SceneBounds(29.0f, 24.0f, 152.0f, 198.0f),
            mapOf(
                "base" to ScenePoint(92f, 196f),
            ),
        )

    val barCounterLight =
        AssetGeometry(
            480f,
            200f,
            SceneBounds(2.0f, 62.0f, 478.0f, 193.0f),
            mapOf(
                "surface_back_left" to ScenePoint(24f, 69f),
                "surface_back_right" to ScenePoint(456f, 69f),
                "surface_front_right" to ScenePoint(476f, 152f),
                "surface_front_left" to ScenePoint(4f, 152f),
            ),
        )

    val barCounterDark =
        AssetGeometry(
            480f,
            200f,
            SceneBounds(2.0f, 62.0f, 478.0f, 193.0f),
            mapOf(
                "surface_back_left" to ScenePoint(24f, 69f),
                "surface_back_right" to ScenePoint(456f, 69f),
                "surface_front_right" to ScenePoint(476f, 152f),
                "surface_front_left" to ScenePoint(4f, 152f),
            ),
        )
}
