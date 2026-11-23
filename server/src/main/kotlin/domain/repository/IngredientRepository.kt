package com.cocktailmaster.domain.repository

import com.cocktailmaster.domain.model.CatalogIngredient
import kotlin.uuid.Uuid

/**
 * Определяет операции доступа к каталогу ингредиентов.
 */
interface IngredientRepository {

    // Метод получения всех ингредиентов
    suspend fun getAll(): List<CatalogIngredient>

    // Метод получения ингредиента по UUID
    suspend fun getById(id: Uuid): CatalogIngredient?
}