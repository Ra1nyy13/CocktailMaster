package io.github.ra1nyy13.cocktailmaster.data.fixture

internal fun preview(
    id: String = "11000",
    title: String = "Mojito",
    image: String = "null",
    extra: String = "",
): String = """{"idDrink":"$id","strDrink":"$title","strDrinkThumb":$image$extra}"""

internal fun details(
    id: String = "11000",
    instructions: String = "Shake the drink.",
    pairs: String = firstPairs,
): String =
    """{"idDrink":"$id","strDrink":"Mojito","strInstructions":"$instructions","strDrinkThumb":"https://example.test/mojito.jpg",$pairs}"""

private val firstPairs =
    """
    "strIngredient1":"Lime","strMeasure1":"1/2 cup",
    "strIngredient2":"  ","strMeasure2":"orphan measure",
    "strIngredient3":"Mint","strMeasure3":"  ",
    "strIngredient10":"Soda","strMeasure10":"30 ml",
    "strIngredient15":"Sugar","strMeasure15":"To taste"
    """.trimIndent()

internal fun drinks(vararg items: String): String = """{"drinks":[${items.joinToString()}]}"""
