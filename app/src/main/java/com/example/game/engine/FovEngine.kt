package com.example.game.engine

import com.example.game.model.LevelMap
import kotlin.math.abs

object FovEngine {

    fun computeFov(level: LevelMap, originX: Int, originY: Int, radius: Int): LevelMap {
        val w = level.width
        val h = level.height
        val vis = CharArray(w * h) { '0' }
        val exp = level.exploredData.toCharArray()

        fun mark(x: Int, y: Int) {
            if (level.inBounds(x, y)) {
                val idx = level.index(x, y)
                vis[idx] = '1'
                exp[idx] = '1'
            }
        }

        mark(originX, originY)

        val minX = (originX - radius).coerceAtLeast(level.originX)
        val maxX = (originX + radius).coerceAtMost(level.originX + w - 1)
        val minY = (originY - radius).coerceAtLeast(level.originY)
        val maxY = (originY + radius).coerceAtMost(level.originY + h - 1)

        val rSq = radius * radius + radius

        for (x in minX..maxX) {
            castRay(level, originX, originY, x, minY, rSq, ::mark)
            castRay(level, originX, originY, x, maxY, rSq, ::mark)
        }
        for (y in minY..maxY) {
            castRay(level, originX, originY, minX, y, rSq, ::mark)
            castRay(level, originX, originY, maxX, y, rSq, ::mark)
        }

        return level.copy(
            exploredData = String(exp),
            visibleData = String(vis)
        )
    }

    fun hasLineOfSight(level: LevelMap, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy

        while (true) {
            if (cx == x1 && cy == y1) return true
            if (!(cx == x0 && cy == y0) && level.tileAt(cx, cy).opaque) {
                return false
            }
            val e2 = 2 * err
            if (e2 > -dy) {
                err -= dy
                cx += sx
            }
            if (e2 < dx) {
                err += dx
                cy += sy
            }
        }
    }

    private inline fun castRay(
        level: LevelMap,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        rSq: Int,
        mark: (Int, Int) -> Unit
    ) {
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy

        while (true) {
            val ddx = cx - x0
            val ddy = cy - y0
            if (ddx * ddx + ddy * ddy > rSq) break
            mark(cx, cy)
            if (cx == x1 && cy == y1) break
            if (!(cx == x0 && cy == y0) && level.tileAt(cx, cy).opaque) break
            val e2 = 2 * err
            if (e2 > -dy) {
                err -= dy
                cx += sx
            }
            if (e2 < dx) {
                err += dx
                cy += sy
            }
        }
    }
}
