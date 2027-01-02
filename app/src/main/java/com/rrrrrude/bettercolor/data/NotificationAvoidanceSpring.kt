package com.rrrrrude.bettercolor.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal class NotificationAvoidanceSpring {
    var value = 0f
        private set
    private var velocity = 0f
    var target = 0f

    fun snapTo(value: Float) {
        this.value = value
        target = value
        velocity = 0f
    }

    fun advance(seconds: Float): Boolean {
        // MiuiHeadsUpPolicy uses FolmeEase.spring(0.82, 0.4) for island avoidance.
        val omega = (2 * PI / 0.4).toFloat()
        val damping = 0.82f * omega
        val frequency = omega * sqrt(1 - 0.82f * 0.82f)
        val displacement = value - target
        val coefficient = (velocity + damping * displacement) / frequency
        val angle = frequency * seconds.coerceIn(0f, 0.05f)
        val decay = exp(-damping * seconds.coerceIn(0f, 0.05f))
        val next = displacement * cos(angle) + coefficient * sin(angle)
        velocity = decay * (-damping * next + frequency * (-displacement * sin(angle) + coefficient * cos(angle)))
        value = target + decay * next
        if (abs(value - target) < 0.25f && abs(velocity) < 1f) {
            snapTo(target)
            return false
        }
        return true
    }
}
