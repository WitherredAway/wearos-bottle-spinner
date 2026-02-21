package com.bottlespinner.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SpinPhysics {
    var rotationDegrees by mutableFloatStateOf(0f)
        private set

    var angularVelocity by mutableFloatStateOf(0f)
        private set

    var isSpinning by mutableStateOf(false)
        private set

    private var lastUpdateTime by mutableLongStateOf(0L)
    private var accumulatedRotaryDelta = 0f
    private var lastRotaryTime = 0L

    companion object {
        private const val FRICTION = 0.985f
        private const val MIN_VELOCITY = 0.5f
        private const val ROTARY_SENSITIVITY = 18f
        private const val VELOCITY_FROM_ROTARY = 12f
        private const val MAX_VELOCITY = 2500f
        private const val FLICK_TIME_WINDOW_MS = 300L
    }

    fun onRotaryInput(delta: Float) {
        val now = System.currentTimeMillis()
        val timeSinceLast = now - lastRotaryTime

        if (timeSinceLast > FLICK_TIME_WINDOW_MS) {
            accumulatedRotaryDelta = 0f
        }

        accumulatedRotaryDelta += delta
        lastRotaryTime = now

        rotationDegrees += delta * ROTARY_SENSITIVITY

        val velocityContribution = delta * VELOCITY_FROM_ROTARY * (1000f / maxOf(timeSinceLast.toFloat(), 16f))
        angularVelocity = (angularVelocity + velocityContribution).coerceIn(-MAX_VELOCITY, MAX_VELOCITY)

        if (!isSpinning && kotlin.math.abs(angularVelocity) > MIN_VELOCITY * 2) {
            isSpinning = true
            lastUpdateTime = now
        }
    }

    fun release() {
        val now = System.currentTimeMillis()
        val timeSinceLastRotary = now - lastRotaryTime

        if (timeSinceLastRotary < FLICK_TIME_WINDOW_MS && kotlin.math.abs(accumulatedRotaryDelta) > 1f) {
            val flickMultiplier = 3.5f
            angularVelocity *= flickMultiplier
            angularVelocity = angularVelocity.coerceIn(-MAX_VELOCITY, MAX_VELOCITY)
        }

        accumulatedRotaryDelta = 0f

        if (kotlin.math.abs(angularVelocity) > MIN_VELOCITY) {
            isSpinning = true
            lastUpdateTime = now
        }
    }

    fun update(currentTimeMs: Long): Boolean {
        if (!isSpinning) return false

        val deltaTime = if (lastUpdateTime == 0L) 16L else (currentTimeMs - lastUpdateTime)
        lastUpdateTime = currentTimeMs

        val dtSeconds = deltaTime / 1000f

        rotationDegrees += angularVelocity * dtSeconds

        rotationDegrees = rotationDegrees % 360f
        if (rotationDegrees < 0f) rotationDegrees += 360f

        angularVelocity *= FRICTION

        val shouldVibrate = kotlin.math.abs(angularVelocity) > 100f

        if (kotlin.math.abs(angularVelocity) < MIN_VELOCITY) {
            angularVelocity = 0f
            isSpinning = false
            return false
        }

        return shouldVibrate
    }

    fun getSpinIntensity(): Float {
        return (kotlin.math.abs(angularVelocity) / MAX_VELOCITY).coerceIn(0f, 1f)
    }
}
