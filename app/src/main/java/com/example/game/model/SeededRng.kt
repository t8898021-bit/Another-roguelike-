package com.example.game.model

import kotlin.math.floor
import kotlin.random.Random

class SeededRng(val seed: Long) {
    private val random = Random(seed)

    fun nextInt(bound: Int): Int = random.nextInt(bound)

    fun nextInt(min: Int, maxInclusive: Int): Int {
        if (maxInclusive <= min) return min
        return random.nextInt(min, maxInclusive + 1)
    }

    fun nextDouble(): Double = random.nextDouble()

    fun nextBoolean(probability: Double = 0.5): Boolean = random.nextDouble() < probability

    fun rollDice(count: Int, sides: Int): Int {
        if (count <= 0 || sides <= 0) return 0
        var total = 0
        repeat(count) {
            total += random.nextInt(1, sides + 1)
        }
        return total
    }

    fun <T> pick(items: List<T>): T = items[random.nextInt(items.size)]

    fun <T> pickOrNull(items: List<T>): T? = if (items.isEmpty()) null else pick(items)

    fun <T> weightedPick(entries: List<Pair<T, Int>>): T {
        val totalWeight = entries.sumOf { it.second.coerceAtLeast(0) }
        if (totalWeight <= 0) return entries.first().first
        var roll = random.nextInt(totalWeight)
        for ((item, weight) in entries) {
            val w = weight.coerceAtLeast(0)
            if (roll < w) return item
            roll -= w
        }
        return entries.last().first
    }

    fun <T> shuffled(items: List<T>): List<T> = items.shuffled(random)

    fun derive(salt: Long): SeededRng = SeededRng(seed xor (salt * 6364136223846793005L + 1442695040888963407L))

    companion object {
        fun hashSeed(text: String): Long {
            val trimmed = text.trim()
            trimmed.toLongOrNull()?.let { return it }
            var h = -3750763034362895579L
            for (ch in trimmed) {
                h = h xor ch.code.toLong()
                h *= 1099511628211L
            }
            return if (h == 0L) 0x5EED1234L else h
        }

        fun randomSeedString(): String {
            val words = listOf("MORGOTH", "ANGBAND", "VALINOR", "MIRKWOOD", "KHAZAD", "GONDOLIN", "NARGOTHROND", "THANGORODRIM")
            val word = words[Random.nextInt(words.size)]
            val num = Random.nextInt(100, 999)
            return "$word-$num"
        }
    }
}

class Noise2D(private val seed: Long) {
    private fun hash(x: Int, y: Int): Double {
        var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return ((h and 0x7FFFFFFFL).toDouble() / Int.MAX_VALUE.toDouble())
    }

    private fun smooth(t: Double): Double = t * t * (3.0 - 2.0 * t)

    private fun lerp(a: Double, b: Double, t: Double): Double = a + t * (b - a)

    fun valueNoise(x: Double, y: Double): Double {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val tx = smooth(x - x0)
        val ty = smooth(y - y0)

        val v00 = hash(x0, y0)
        val v10 = hash(x0 + 1, y0)
        val v01 = hash(x0, y0 + 1)
        val v11 = hash(x0 + 1, y0 + 1)

        val nx0 = lerp(v00, v10, tx)
        val nx1 = lerp(v01, v11, tx)
        return lerp(nx0, nx1, ty)
    }

    fun fbm(x: Double, y: Double, octaves: Int = 4, persistence: Double = 0.5): Double {
        var total = 0.0
        var frequency = 1.0
        var amplitude = 1.0
        var maxValue = 0.0
        repeat(octaves) {
            total += valueNoise(x * frequency, y * frequency) * amplitude
            maxValue += amplitude
            amplitude *= persistence
            frequency *= 2.0
        }
        return if (maxValue == 0.0) 0.0 else total / maxValue
    }
}
