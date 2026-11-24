package com.litephone.app.domain

import com.litephone.app.domain.model.DailyStepsSnapshot

/**
 * Pure daily step calculator that converts cumulative hardware sensor counts since boot
 * into today's step count, handling date rollovers and device reboots cleanly.
 */
object StepCounterCalculator {

    private const val MAX_REASONABLE_DELTA = 200_000L

    fun update(
        previous: DailyStepsSnapshot,
        currentSensorTotal: Long,
        todayDateIso: String,
    ): DailyStepsSnapshot {
        if (currentSensorTotal < 0L || todayDateIso.isBlank()) {
            return previous
        }

        if (
            previous.dateIso != todayDateIso ||
            previous.baselineSensorSteps < 0L ||
            previous.lastSensorSteps < 0L
        ) {
            return DailyStepsSnapshot(
                dateIso = todayDateIso,
                baselineSensorSteps = currentSensorTotal,
                lastSensorSteps = currentSensorTotal,
                todaySteps = 0,
            )
        }

        return if (currentSensorTotal >= previous.lastSensorSteps) {
            val delta = (currentSensorTotal - previous.lastSensorSteps)
                .coerceIn(0L, MAX_REASONABLE_DELTA)
            previous.copy(
                lastSensorSteps = currentSensorTotal,
                todaySteps = previous.todaySteps + delta.toInt(),
            )
        } else {
            // Device reboot reset the cumulative sensor counter below the last persisted reading.
            val rebootSteps = currentSensorTotal.coerceIn(0L, MAX_REASONABLE_DELTA).toInt()
            previous.copy(
                baselineSensorSteps = 0L,
                lastSensorSteps = currentSensorTotal,
                todaySteps = previous.todaySteps + rebootSteps,
            )
        }
    }

    fun effectiveTodaySteps(snapshot: DailyStepsSnapshot, todayDateIso: String): Int {
        return if (snapshot.dateIso == todayDateIso) {
            snapshot.todaySteps.coerceAtLeast(0)
        } else {
            0
        }
    }
}
