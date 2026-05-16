package com.mockloc.service

import android.content.Context
import android.provider.Settings
import android.view.View
import com.mockloc.core.animation.AnimationManager

class WindowAnimationHelper(private val context: Context) {

    private val areAnimationsDisabled: Boolean by lazy {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1f
            ) == 0f
        } catch (e: Exception) {
            false
        }
    }

    fun fadeIn(view: View, duration: Long = DEFAULT_FADE_DURATION) {
        if (areAnimationsDisabled) {
            view.alpha = 1f
            return
        }
        AnimationManager.fadeIn(view, duration)
    }

    fun fadeOut(view: View, duration: Long = DEFAULT_FADE_DURATION, onComplete: (() -> Unit)? = null) {
        if (areAnimationsDisabled) {
            view.alpha = 0f
            onComplete?.invoke()
            return
        }
        AnimationManager.fadeOut(view, duration, onComplete)
    }

    fun fadeOutMultipleViews(views: List<View>, duration: Long = DEFAULT_FADE_DURATION, onComplete: () -> Unit) {
        if (views.isEmpty()) {
            onComplete()
            return
        }

        if (areAnimationsDisabled) {
            views.forEach { it.alpha = 0f }
            onComplete()
            return
        }

        fun fadeOutNext(index: Int) {
            if (index >= views.size) {
                onComplete()
                return
            }
            fadeOut(views[index], duration) {
                fadeOutNext(index + 1)
            }
        }

        fadeOutNext(0)
    }

    fun fadeOutAndRemove(
        view: View?,
        removeView: () -> Unit,
        onComplete: (() -> Unit)? = null
    ) {
        if (view == null || view.parent == null) {
            onComplete?.invoke()
            return
        }

        if (areAnimationsDisabled) {
            view.alpha = 0f
            removeView()
            onComplete?.invoke()
            return
        }

        fadeOut(view) {
            removeView()
            onComplete?.invoke()
        }
    }

    companion object {
        private const val DEFAULT_FADE_DURATION = 200L
    }
}
