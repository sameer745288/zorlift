package io.github.sameer745288.zorlift.data.food

import io.github.sameer745288.zorlift.data.database.NutritionColumns
import io.github.sameer745288.zorlift.domain.food.Nutrition

internal fun NutritionColumns.toNutrition() = Nutrition(kcalTenths, proteinMilligrams, carbsMilligrams, fatMilligrams)

internal fun Nutrition.toColumns() = NutritionColumns(kcalTenths, proteinMilligrams, carbsMilligrams, fatMilligrams)
