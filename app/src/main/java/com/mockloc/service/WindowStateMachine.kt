package com.mockloc.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import timber.log.Timber

enum class WindowType {
    JOYSTICK, MAP, HISTORY, ROUTE_CONTROL
}

enum class WindowState {
    HIDDEN,
    SHOWING_JOYSTICK,
    SHOWING_MAP,
    SHOWING_HISTORY,
    SHOWING_ROUTE_CONTROL,
    TRANSITIONING;

    fun isVisible(): Boolean = this != HIDDEN && this != TRANSITIONING

    fun toWindowType(): WindowType? = when (this) {
        SHOWING_JOYSTICK -> WindowType.JOYSTICK
        SHOWING_MAP -> WindowType.MAP
        SHOWING_HISTORY -> WindowType.HISTORY
        SHOWING_ROUTE_CONTROL -> WindowType.ROUTE_CONTROL
        else -> null
    }

    companion object {
        fun fromWindowType(type: WindowType): WindowState = when (type) {
            WindowType.JOYSTICK -> SHOWING_JOYSTICK
            WindowType.MAP -> SHOWING_MAP
            WindowType.HISTORY -> SHOWING_HISTORY
            WindowType.ROUTE_CONTROL -> SHOWING_ROUTE_CONTROL
        }
    }
}

class WindowStateMachine {

    companion object {
        private const val DEBOUNCE_MS = 200L
    }

    private val _currentState = MutableStateFlow(WindowState.HIDDEN)
    val currentState: StateFlow<WindowState> = _currentState

    private var lastTransitionTimeMs: Long = 0L

    fun canTransition(target: WindowType): Boolean {
        val now = System.currentTimeMillis()
        val elapsed = now - lastTransitionTimeMs
        if (elapsed < DEBOUNCE_MS) {
            Timber.w("WindowStateMachine: debounce blocked transition to $target (${elapsed}ms < ${DEBOUNCE_MS}ms)")
            return false
        }
        val targetState = WindowState.fromWindowType(target)
        if (_currentState.value == targetState) {
            Timber.d("WindowStateMachine: already in $targetState, skipping")
            return false
        }
        if (_currentState.value == WindowState.TRANSITIONING) {
            Timber.w("WindowStateMachine: transition in progress, cannot transition to $target")
            return false
        }
        return true
    }

    fun transition(target: WindowType): Boolean {
        if (!canTransition(target)) return false

        val previousState = _currentState.value
        _currentState.value = WindowState.TRANSITIONING
        lastTransitionTimeMs = System.currentTimeMillis()
        Timber.d("WindowStateMachine: $previousState → TRANSITIONING (target=$target)")
        return true
    }

    fun completeTransition(target: WindowType) {
        val targetState = WindowState.fromWindowType(target)
        _currentState.value = targetState
        Timber.d("WindowStateMachine: TRANSITIONING → $targetState")
    }

    fun transitionToHidden() {
        val previous = _currentState.value
        _currentState.value = WindowState.HIDDEN
        lastTransitionTimeMs = System.currentTimeMillis()
        Timber.d("WindowStateMachine: $previous → HIDDEN")
    }

    fun reset() {
        _currentState.value = WindowState.HIDDEN
        lastTransitionTimeMs = 0L
    }

    fun isShowing(windowType: WindowType): Boolean {
        return _currentState.value == WindowState.fromWindowType(windowType)
    }

    fun isAnyVisible(): Boolean = _currentState.value.isVisible()
}
