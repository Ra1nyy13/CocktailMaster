package io.github.ra1nyy13.cocktailmaster.data.fixture

internal val selectedIds = listOf(id(1), id(2))

internal fun generatedJson(
    amount: String = "30.123456789012345678901",
    unit: String = "ML",
): String =
    """
    {
      "id": "${id(50)}",
      "source": "GEMINI",
      "name": "Лаймовый вечер",
      "instructions": "Добавить и перемешать.",
      "method": "STIR",
      "ingredients": [
        {"id":"${id(51)}","catalogId":"${id(1)}","name":"Джин","quantity":{"amount":$amount,"unit":"$unit"}},
        {"id":"${id(52)}","catalogId":"${id(2)}","name":"Лайм","quantity":{"amount":20,"unit":"G"}}
      ],
      "plan":{"type":"STRUCTURED","steps":[
        {"type":"INGREDIENT","recipeIngredientId":"${id(52)}","action":"SQUEEZE"},
        {"type":"INGREDIENT","recipeIngredientId":"${id(51)}","action":"ADD"},
        {"type":"INGREDIENT","recipeIngredientId":"${id(52)}","action":"ADD"},
        {"type":"MIXING","method":"STIR"}
      ]}
    }
    """.trimIndent()
