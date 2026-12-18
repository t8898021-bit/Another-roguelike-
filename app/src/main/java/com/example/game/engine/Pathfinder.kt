package com.example.game.engine

import com.example.game.model.LevelMap
import com.example.game.model.TileType
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.max

object Pathfinder {

    private data class Node(val x: Int, val y: Int, val g: Int, val f: Int) : Comparable<Node> {
        override fun compareTo(other: Node): Int = f.compareTo(other.f)
    }

    fun nextStepToward(
        level: LevelMap,
        startX: Int,
        startY: Int,
        goalX: Int,
        goalY: Int,
        requireExplored: Boolean = true,
        maxVisited: Int = 650
    ): Pair<Int, Int>? {
        if (startX == goalX && startY == goalY) return null
        if (!level.inBounds(startX, startY) || !level.inBounds(goalX, goalY)) return null

        val w = level.width
        val open = PriorityQueue<Node>()
        val gScore = HashMap<Int, Int>()
        val cameFrom = HashMap<Int, Int>()
        val closed = HashSet<Int>()

        val startKey = level.index(startX, startY)
        val goalKey = level.index(goalX, goalY)
        gScore[startKey] = 0
        open.add(Node(startX, startY, 0, heuristic(startX, startY, goalX, goalY)))

        var visited = 0
        while (open.isNotEmpty() && visited < maxVisited) {
            val current = open.poll() ?: break
            val curKey = level.index(current.x, current.y)
            if (curKey == goalKey) {
                return reconstructFirstStep(cameFrom, startKey, goalKey, w, level.originX, level.originY)
            }
            if (!closed.add(curKey)) continue
            visited++

            for (dy in -1..1) {
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = current.x + dx
                    val ny = current.y + dy
                    if (!level.inBounds(nx, ny)) continue
                    val nKey = level.index(nx, ny)
                    if (closed.contains(nKey)) continue

                    val tile = level.tileAt(nx, ny)
                    val isGoal = nKey == goalKey
                    val passable = tile.walkable || tile == TileType.CLOSED_DOOR || isGoal
                    if (!passable) continue
                    if (requireExplored && !level.isExplored(nx, ny) && !isGoal) continue

                    val stepCost = if (dx != 0 && dy != 0) 14 else 10
                    val tentativeG = current.g + stepCost
                    val prevG = gScore[nKey]
                    if (prevG == null || tentativeG < prevG) {
                        cameFrom[nKey] = curKey
                        gScore[nKey] = tentativeG
                        open.add(Node(nx, ny, tentativeG, tentativeG + heuristic(nx, ny, goalX, goalY) * 10))
                    }
                }
            }
        }
        return null
    }

    private fun heuristic(x0: Int, y0: Int, x1: Int, y1: Int): Int =
        max(abs(x1 - x0), abs(y1 - y0))

    private fun reconstructFirstStep(
        cameFrom: Map<Int, Int>,
        startKey: Int,
        goalKey: Int,
        w: Int,
        originX: Int,
        originY: Int
    ): Pair<Int, Int>? {
        var cur = goalKey
        var safety = 0
        while (safety++ < 1500) {
            val prev = cameFrom[cur] ?: return null
            if (prev == startKey) {
                return (originX + cur % w) to (originY + cur / w)
            }
            cur = prev
        }
        return null
    }
}
