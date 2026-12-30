package com.milmargens.sim

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object SolarClock {
    const val MILLIS_PER_DAY = 900_000
    const val MILLIS_PER_QUARTER = MILLIS_PER_DAY / 4
    const val MILLIS_PER_AGENT_TICK = MILLIS_PER_DAY / 96
    val speeds = listOf(1, 2, 4, 8, 16)

    fun altitude(timeOfDay: Float): Float = -cos(timeOfDay * (2f * Math.PI.toFloat()))

    fun darkness(timeOfDay: Float): Float =
        ((0.24f - altitude(timeOfDay)) / 0.48f).coerceIn(0f, 1f)

    fun minuteOfDay(world: WorldSnapshot): Int = world.solarMillis * 1440 / MILLIS_PER_DAY

    fun nextMilestone(world: WorldSnapshot): Int {
        val interval = if (world.mode == GameMode.STORY) MILLIS_PER_QUARTER else MILLIS_PER_AGENT_TICK
        return (world.solarMillis / interval + 1) * interval
    }

    /** Pure advance on a simulated time budget. All checkpoints run in order, even at 16×. */
    fun advance(world: WorldSnapshot, budgetMillis: Long, nowMs: Long, manual: Boolean = false): SimulationStepResult {
        var state = if (manual) world.copy(paused = false) else world
        var remaining = budgetMillis.coerceAtLeast(0)
        var accumulated = SimulationStepResult(world)
        while (remaining > 0 && !state.paused) {
            val boundary = nextMilestone(state)
            val toBoundary = boundary - state.solarMillis
            if (remaining < toBoundary) {
                state = state.copy(solarMillis = state.solarMillis + remaining.toInt())
                break
            }
            remaining -= toBoundary
            if (boundary % MILLIS_PER_QUARTER == 0) {
                val step = WorldSimulation.advanceTurn(state.copy(solarMillis = boundary - 1), nowMs)
                state = step.snapshot
                accumulated = accumulated.followedBy(step)
            } else {
                state = state.copy(solarMillis = boundary)
            }
            if (state.mode != GameMode.STORY && !state.paused) {
                state = ResidentAi.step(state)
                val shipments = state.caravans.size
                state = EconomyEngine.transit(state)
                if (shipments > state.caravans.size && accumulated.soundCue == null) accumulated = accumulated.copy(soundCue = "coin")
                state = SocietyAndRivalsEngine.stepSquadsAndConvoysRealtime(state, MILLIS_PER_AGENT_TICK / 1000f, 1)
            }
        }
        return accumulated.copy(snapshot = if (manual) state.copy(paused = true) else state)
    }
}

object RegionalClimate {
    fun baseline(world: WorldSnapshot, index: Int): Float {
        val latitude = index / world.gridSize / (world.gridSize - 1f)
        val seasonal = when (world.season) {
            Season.WATERS -> 0f
            Season.FLOWERS -> 3f
            Season.SUN -> 8f
            Season.MIST -> -8f
        }
        return 30f - latitude * 13f - world.elevation[index] * 3.7f +
            (50 - world.moisture[index]) * 0.075f + seasonal - if (world.day < world.ashUntilDay) 9f else 0f
    }

    fun hourlyOffset(timeOfDay: Float): Float = sin((timeOfDay - 0.36f) * (2f * Math.PI.toFloat())) * 8f

    fun temperatureAt(world: WorldSnapshot, x: Int, y: Int): Int =
        (baseline(world, world.idx(x.coerceIn(0, world.gridSize - 1), y.coerceIn(0, world.gridSize - 1))) +
            hourlyOffset(world.timeOfDay)).roundToInt()

    fun averageAt(world: WorldSnapshot, x: Int, y: Int): Int {
        var total = 0f
        var samples = 0
        for (dy in -4..4 step 2) for (dx in -4..4 step 2) {
            if (world.inBounds(x + dx, y + dy)) {
                total += baseline(world, world.idx(x + dx, y + dy))
                samples++
            }
        }
        return (total / samples.coerceAtLeast(1) + hourlyOffset(world.timeOfDay)).roundToInt()
    }
}
