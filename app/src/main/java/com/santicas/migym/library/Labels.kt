package com.santicas.migym.library

val zoneLabels = mapOf(
    "chest" to "Pecho", "back" to "Espalda", "shoulders" to "Hombros", "arms" to "Brazos",
    "forearms" to "Antebrazos", "core" to "Abdomen y core", "legs" to "Muslos y glúteos",
    "lower_legs" to "Pantorrillas", "neck" to "Cuello",
)

val muscleZones = mapOf(
    "chest" to "chest", "lats" to "back", "back" to "back", "traps" to "back", "lower_back" to "back",
    "shoulders" to "shoulders", "biceps" to "arms", "triceps" to "arms", "forearms" to "forearms",
    "core" to "core", "obliques" to "core", "glutes" to "legs", "quads" to "legs",
    "hamstrings" to "legs", "adductors" to "legs", "calves" to "lower_legs",
    "tibialis" to "lower_legs", "neck" to "neck",
)

val muscleLabels = mapOf(
    "chest" to "Pectorales", "shoulders" to "Deltoides", "triceps" to "Tríceps", "biceps" to "Bíceps",
    "forearms" to "Antebrazos", "lats" to "Dorsal ancho", "back" to "Espalda media y alta",
    "traps" to "Trapecio", "lower_back" to "Zona lumbar", "core" to "Abdominales",
    "obliques" to "Oblicuos", "glutes" to "Glúteos", "quads" to "Cuádriceps",
    "hamstrings" to "Isquiotibiales", "calves" to "Gemelos", "tibialis" to "Tibial anterior",
    "neck" to "Cuello", "adductors" to "Aductores",
)

val equipmentLabels = mapOf(
    "none" to "Sin equipo", "ab-wheel" to "Rueda abdominal", "anchor" to "Anclaje para los pies",
    "backpack" to "Morral", "band" to "Banda de resistencia", "barbell" to "Barra",
    "battle-ropes" to "Cuerdas de batalla", "bench" to "Banco", "cable" to "Polea",
    "captains-chair" to "Silla romana con respaldo", "cardio-machine" to "Máquina de cardio",
    "decline-bench" to "Banco declinado", "doorway" to "Marco de puerta", "dumbbell" to "Mancuernas",
    "ez-bar" to "Barra Z", "foam-roller" to "Rodillo de espuma", "glute-ham-developer" to "Banco GHD",
    "incline-bench" to "Banco inclinado", "jump-rope" to "Lazo para saltar", "kettlebell" to "Pesa rusa",
    "landmine" to "Landmine", "machine" to "Máquina", "medicine-ball" to "Balón medicinal",
    "mini-band" to "Mini banda", "parallel-bars" to "Paralelas", "parallettes" to "Paralelas bajas",
    "plate" to "Disco", "plyo-box" to "Cajón pliométrico", "post" to "Poste firme",
    "preacher-bench" to "Banco predicador", "pull-up-bar" to "Barra de dominadas",
    "roman-chair" to "Banco romano", "smith-machine" to "Máquina Smith", "squat-rack" to "Rack de sentadillas",
    "stability-ball" to "Pelota suiza", "step" to "Escalón", "suspension-trainer" to "TRX",
    "table" to "Mesa firme", "towel" to "Toalla", "trap-bar" to "Barra hexagonal", "wall" to "Pared",
    "wrist-roller" to "Rodillo de muñeca",
)

val categoryLabels = mapOf(
    "compound" to "Compuesto", "isolation" to "Aislamiento", "conditioning" to "Acondicionamiento",
    "mobility" to "Movilidad", "stretch" to "Estiramiento",
)

val levelLabels = mapOf("beginner" to "Principiante", "intermediate" to "Intermedio", "advanced" to "Avanzado")

val frameLabels = mapOf("start" to "Inicio", "mid" to "Medio", "end" to "Final", "hold" to "Posición")

fun Map<String, String>.label(key: String): String = this[key] ?: key.replace('-', ' ')
