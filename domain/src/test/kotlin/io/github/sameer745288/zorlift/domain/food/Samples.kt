package io.github.sameer745288.zorlift.domain.food

internal fun food(
    name: String,
    nutrition: Nutrition,
    vararg portions: FoodPortion,
) = Food(
    id = name,
    name = name,
    otherNames = emptyList(),
    detail = null,
    diet = Diet.VEG,
    variants = listOf(FoodVariant(name, FoodForm.AS_SOLD, nutrition, portions.toList())),
    isOwn = false,
)

internal fun recipe(
    name: String,
    vararg ingredients: Pair<Food, Int>,
    minutes: Int = 25,
    cookedGrams: Int? = null,
) = Recipe(
    id = name,
    name = name,
    diet = Diet.VEG,
    servings = 2,
    minutes = minutes,
    goodFor = listOf(Meal.DINNER),
    toTaste = null,
    cookedGrams = cookedGrams,
    ingredients = ingredients.map { (food, grams) -> Ingredient(food.id, food, food.variants.single(), grams) },
    steps = emptyList(),
    isSaved = false,
    isOwn = false,
    copiedFromId = null,
)
