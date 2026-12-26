package com.santicas.migym.data

/** Ejercicios repetidos que se unieron con su principal. */
private val merged = mapOf(
    "baithak" to "hindu-squat",
    "band-good-morning" to "good-morning",
    "band-overhead-triceps-extension" to "overhead-triceps-extension",
    "band-pull-aparts" to "band-pull-apart",
    "barbell-rollout" to "ab-wheel-rollout",
    "battle-rope-alternating-waves" to "battle-rope-double-waves",
    "bodyweight-squats" to "bodyweight-squat",
    "cable-fly" to "cable-crossover",
    "cable-lying-leg-curl" to "leg-curl",
    "cable-reverse-curl" to "reverse-curl",
    "clamshell" to "clamshells",
    "dand" to "hindu-push-up",
    "donkey-kick" to "donkey-kicks",
    "dumbbell-bench-press" to "dumbbell-chest-press",
    "dumbbell-curl" to "biceps-curl",
    "exercise-bike" to "stationary-bike",
    "fire-hydrant" to "fire-hydrants",
    "flat-bench-press" to "bench-press",
    "glute-bridges" to "glute-bridge",
    "hamstring-curl" to "leg-curl",
    "hyperextension" to "back-extensions",
    "jackknife-sit-up" to "v-up",
    "kettlebell-front-rack-carry" to "dumbbell-front-rack-carry",
    "lunge" to "reverse-lunge",
    "lying-leg-curl" to "leg-curl",
    "lying-triceps-extension" to "skull-crushers",
    "machine-fly" to "pec-deck",
    "military-press" to "overhead-press",
    "monster-walk" to "band-lateral-walk",
    "neutral-grip-seated-row" to "seated-cable-row",
    "reverse-fly" to "rear-delt-fly",
    "rope-pushdown" to "tricep-pushdowns",
    "scissor-kicks" to "flutter-kicks",
    "seated-row" to "seated-cable-row",
    "side-lateral-raise" to "lateral-raises",
    "single-arm-cable-lat-pulldown" to "lat-pulldown",
    "skipping" to "jump-rope",
    "small-arm-circles" to "arm-circles",
    "spot-jogging" to "high-knees",
    "standing-march" to "marching-in-place",
    "stiff-leg-deadlift" to "romanian-deadlift",
    "v-bar-row" to "seated-cable-row",
    "walking-lunge" to "dumbbell-lunge",
    "wide-grip-lat-pulldown" to "lat-pulldown",
)

fun current(id: String) = merged[id] ?: id

/** Pasa rutina y registros guardados a los ids actuales, sin perder nada. */
fun AppData.mergeDuplicates() = copy(
    routines = routines.map { r ->
        r.copy(days = r.days.map { d -> d.copy(items = d.items.map { it.copy(exerciseId = current(it.exerciseId)) }) })
    },
    logs = logs.map { it.copy(exerciseId = current(it.exerciseId)) },
    swaps = swaps.mapValues { current(it.value) },
    assisted = assisted.mapKeys { current(it.key) },
)
