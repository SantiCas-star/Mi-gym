package com.santicas.migym.library

val bodyPartLabels = mapOf(
    "chest" to "Pecho", "back" to "Espalda", "shoulders" to "Hombros",
    "upper_arms" to "Brazos", "lower_arms" to "Antebrazos", "core" to "Abdomen y core",
    "upper_legs" to "Muslos y glúteos", "lower_legs" to "Pantorrillas", "full_body" to "Cuerpo completo",
)

val muscleLabels = mapOf(
    "abductors" to "Abductores", "adductors" to "Aductores", "anterior_deltoid" to "Deltoides anterior",
    "biceps_brachii" to "Bíceps", "brachialis" to "Braquial", "brachioradialis" to "Braquiorradial",
    "erector_spinae" to "Erectores espinales", "forearm_extensors" to "Extensores del antebrazo",
    "forearm_flexors" to "Flexores del antebrazo", "forearms" to "Antebrazos",
    "gastrocnemius" to "Gemelos", "gluteus_maximus" to "Glúteo mayor", "gluteus_medius" to "Glúteo medio",
    "hamstrings" to "Isquiotibiales", "hip_flexors" to "Flexores de cadera",
    "infraspinatus_teres_minor" to "Infraespinoso y redondo menor", "lateral_deltoid" to "Deltoides lateral",
    "latissimus_dorsi" to "Dorsal ancho", "obliques" to "Oblicuos", "pectoralis_major" to "Pectoral mayor",
    "posterior_deltoid" to "Deltoides posterior", "quadratus_lumborum" to "Cuadrado lumbar",
    "quadriceps" to "Cuádriceps", "rectus_abdominis" to "Recto abdominal", "rhomboids" to "Romboides",
    "serratus_anterior" to "Serrato anterior", "soleus" to "Sóleo", "supraspinatus" to "Supraespinoso",
    "tibialis_anterior" to "Tibial anterior", "transverse_abdominis" to "Transverso abdominal",
    "trapezius" to "Trapecio", "triceps_brachii" to "Tríceps",
)

val equipmentLabels = mapOf(
    "none" to "Sin equipo", "ab_crunch_machine" to "Máquina de abdominales", "ab_wheel" to "Rueda abdominal",
    "air_bike" to "Bicicleta de aire", "assisted_pullup_machine" to "Máquina de dominadas asistidas",
    "back_extension_machine" to "Máquina de extensión lumbar", "barbell" to "Barra",
    "battle_rope" to "Cuerdas de batalla", "bicep_curl_machine" to "Máquina de curl de bíceps",
    "bicycle" to "Bicicleta", "bosu_ball" to "Bosu", "cable" to "Polea",
    "chest_fly_machine" to "Máquina de aperturas", "chest_press_machine" to "Máquina de press de pecho",
    "climbing_rope" to "Cuerda para trepar", "dip_machine" to "Máquina de fondos",
    "dip_station" to "Paralelas", "donkey_calf_raise_machine" to "Máquina de gemelos tipo burro",
    "dumbbell" to "Mancuernas", "elliptical" to "Elíptica", "ez_bar" to "Barra Z",
    "flat_bench" to "Banco plano", "glute_ham_developer" to "Banco GHD", "hack_squat" to "Sentadilla hack",
    "hip_abduction_machine" to "Máquina de abducción", "hip_adduction_machine" to "Máquina de aducción",
    "hip_thrust_machine" to "Máquina de hip thrust", "jump_rope" to "Lazo para saltar",
    "kettlebell" to "Pesa rusa", "lat_pulldown_machine" to "Máquina de jalón",
    "leg_curl" to "Máquina de curl femoral", "leg_extension" to "Máquina de extensión de piernas",
    "leg_press" to "Prensa de piernas", "loop_band" to "Banda circular", "medicine_ball" to "Balón medicinal",
    "pec_deck" to "Pec deck", "plate_loaded_dip_machine" to "Máquina de fondos con discos",
    "plate_loaded_lateral_raise_machine" to "Elevaciones laterales con discos", "plates" to "Discos",
    "plyo_box" to "Cajón pliométrico", "preacher_curl_machine" to "Máquina de curl predicador",
    "pull_up_bar" to "Barra de dominadas", "resistance_band" to "Banda de resistencia",
    "reverse_fly_machine" to "Máquina de aperturas inversas", "rings" to "Anillas", "rower" to "Remo",
    "sandbag" to "Saco de arena", "seated_calf_raise_machine" to "Máquina de gemelos sentado",
    "seated_row_machine" to "Máquina de remo sentado", "shoulder_press_machine" to "Máquina de press de hombro",
    "shrug_machine" to "Máquina de encogimientos", "ski_erg" to "SkiErg", "slam_ball" to "Balón de golpeo",
    "sled" to "Trineo", "smith_machine" to "Máquina Smith", "stability_ball" to "Pelota suiza",
    "stair_climber" to "Escaladora", "standing_calf_raise_machine" to "Máquina de gemelos de pie",
    "stationary_bike" to "Bicicleta estática", "suspension_trainer" to "Cintas de suspensión (TRX)",
    "trap_bar" to "Barra hexagonal", "treadmill" to "Caminadora",
    "tricep_extension_machine" to "Máquina de tríceps", "wall_ball" to "Wall ball",
    "wrist_roller" to "Rodillo de muñeca",
)

fun Map<String, String>.label(key: String): String = this[key] ?: key.replace('_', ' ')
