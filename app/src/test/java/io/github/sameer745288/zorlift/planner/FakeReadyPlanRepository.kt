package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository

class FakeReadyPlanRepository(
    private vararg val plans: ReadyPlan,
) : ReadyPlanRepository {
    override suspend fun all() = plans.toList()
}
