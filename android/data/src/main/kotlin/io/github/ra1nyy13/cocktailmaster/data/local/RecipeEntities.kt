package io.github.ra1nyy13.cocktailmaster.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recipes",
    indices = [
        Index(value = ["source", "source_recipe_id"], unique = true),
        Index(value = ["saved_at", "id"], orders = [Index.Order.DESC, Index.Order.ASC]),
    ],
)
internal data class RecipeEntity(
    @PrimaryKey @ColumnInfo(collate = ColumnInfo.NOCASE) val id: String,
    val name: String,
    val source: String,
    @ColumnInfo(name = "source_recipe_id") val sourceRecipeId: String?,
    val instructions: String,
    val method: String?,
    @ColumnInfo(name = "plan_type") val planType: String,
    @ColumnInfo(name = "saved_at") val savedAt: Long,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
)

@Entity(
    tableName = "recipe_ingredients",
    primaryKeys = ["recipe_id", "id"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["recipe_id", "position"], unique = true)],
)
internal data class RecipeIngredientEntity(
    @ColumnInfo(name = "recipe_id", collate = ColumnInfo.NOCASE) val recipeId: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val id: String,
    val position: Int,
    @ColumnInfo(name = "catalog_id", collate = ColumnInfo.NOCASE) val catalogId: String?,
    val name: String,
    val origin: String,
    @ColumnInfo(name = "quantity_type") val quantityType: String,
    val amount: String?,
    val unit: String?,
    @ColumnInfo(name = "original_text") val originalText: String?,
)

@Entity(
    tableName = "preparation_steps",
    primaryKeys = ["recipe_id", "position"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RecipeIngredientEntity::class,
            parentColumns = ["recipe_id", "id"],
            childColumns = ["recipe_id", "recipe_ingredient_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["recipe_id", "recipe_ingredient_id"])],
)
internal data class PreparationStepEntity(
    @ColumnInfo(name = "recipe_id", collate = ColumnInfo.NOCASE) val recipeId: String,
    val position: Int,
    @ColumnInfo(name = "step_type") val stepType: String,
    @ColumnInfo(name = "recipe_ingredient_id", collate = ColumnInfo.NOCASE) val recipeIngredientId: String?,
    val action: String?,
    @ColumnInfo(name = "mixing_method") val mixingMethod: String?,
)

internal data class RecipeWithDetails(
    val recipe: RecipeEntity,
    val ingredients: List<RecipeIngredientEntity>,
    val steps: List<PreparationStepEntity>,
)
