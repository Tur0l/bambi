package com.shieldstream.tv.player

import kotlin.math.abs

/*
 * Fork táctil: un ajuste aproximado para cuando el usuario pulsa Auto y no sale ninguno seguro (subtítulos de otra copia
 * de la película). Solo desfases: con un subtítulo CAM real (20-dic-2026) todos los cálculos sin cambio de velocidad
 * acertaron y los disparatados salieron de probar otra velocidad, que además estropearía toda la película.
 */

/** El mejor desfase para estas frases del vídeo, sin cambiar la velocidad y sin buscar a más de dos minutos. */
internal fun approximateGuess(
    reference: EmbeddedReference,
    external: List<SubInterval>,
    isActive: () -> Boolean,
): SyncResult? = SubtitleSync.align(
    reference.intervals, listOf(reference.sampledWindow), external, isActive,
    maxOffsetMs = APPROXIMATE_MAX_OFFSET_MS, scales = doubleArrayOf(1.0),
)

/**
 * Manda el calculado con más frases, que es el que menos acierta por casualidad. Si se parece poco, tiene que
 * respaldarlo el de la otra muestra.
 */
internal fun approximateTiming(guesses: List<SyncResult>): SubtitleTiming? {
    val best = guesses.maxWithOrNull(compareBy({ it.referenceCues }, { it.correlation })) ?: return null
    val backed = guesses.any { it !== best && abs(it.timing.offsetMs - best.timing.offsetMs) <= APPROXIMATE_TOLERANCE_MS }
    val needed = if (backed) APPROXIMATE_BACKED_CORRELATION else APPROXIMATE_ALONE_CORRELATION
    return best.timing.takeIf { best.correlation >= needed }
}

private const val APPROXIMATE_MAX_OFFSET_MS = 120_000L
private const val APPROXIMATE_TOLERANCE_MS = 2_000L
private const val APPROXIMATE_BACKED_CORRELATION = 0.4f
private const val APPROXIMATE_ALONE_CORRELATION = 0.6f
