package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate

/** What is at home, and what the shopping list is made from. */
data class Kitchen(
    val foods: List<KitchenFood> = emptyList(),
    /** Null when there has not been one yet. */
    val list: ShoppingChoice? = null,
)

/** Only what is there and not how much, because nobody weighs what is left. */
data class KitchenFood(
    val foodId: String,
    val status: KitchenStatus,
    val since: LocalDate,
)

/** Stored by name. */
enum class KitchenStatus {
    AT_HOME,

    /** Goes on every list until it is there again. */
    RUNNING_LOW,

    /** Only goes on a list that needs it. */
    USED_UP,
}

/** What is eaten or spoilt within a week, so that it can not stay at home for ever. */
val Food.isFresh: Boolean
    get() = shopSection == ShopSection.VEGETABLES_AND_FRUIT || shopSection == ShopSection.DAIRY_EGGS_AND_MEAT

fun Kitchen.hasAtHome(
    food: Food,
    today: LocalDate,
): Boolean =
    foods.any {
        it.foodId == food.id && it.status == KitchenStatus.AT_HOME &&
            (!food.isFresh || today < it.since.plusDays(FRESH_DAYS))
    }

fun Kitchen.isRunningLow(food: Food): Boolean =
    foods.any { it.foodId == food.id && it.status == KitchenStatus.RUNNING_LOW }

/** Out of the bag, off the list and into the kitchen. */
fun Kitchen.putAway(
    foodIds: Set<String>,
    today: LocalDate,
): Kitchen =
    foodIds
        .fold(this) { kitchen, id -> kitchen.with(id, KitchenStatus.AT_HOME, today) }
        .run { copy(list = list?.copy(items = list.items.filter { it.foodId !in foodIds })) }

fun Kitchen.runLow(
    foodId: String,
    today: LocalDate,
): Kitchen = with(foodId, KitchenStatus.RUNNING_LOW, today)

fun Kitchen.useUp(
    foodId: String,
    today: LocalDate,
): Kitchen = with(foodId, KitchenStatus.USED_UP, today)

/** Whatever was in the bag is not what is missing now. */
private fun Kitchen.with(
    foodId: String,
    status: KitchenStatus,
    today: LocalDate,
): Kitchen =
    copy(foods = foods.filter { it.foodId != foodId } + KitchenFood(foodId, status, today))
        .tick(foodId, grams = null, isTicked = false)

/** Takes back what happened to these foods since [before]. Everything else stays as it is now. */
fun Kitchen.restore(
    before: Kitchen,
    foodIds: Set<String>,
): Kitchen =
    copy(
        foods = foods.filter { it.foodId !in foodIds } + before.foods.filter { it.foodId in foodIds },
        list =
            list?.copy(
                items =
                    list.items.filter { it.foodId !in foodIds } +
                        before.list
                            ?.items
                            .orEmpty()
                            .filter { it.foodId in foodIds },
            ),
    )

const val FRESH_DAYS = 7L
