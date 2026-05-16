package com.mockloc.core.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator

object FeedbackAnimator {

    fun pulse(view: View, duration: Long = AnimationManager.Duration.NORMAL, repeatCount: Int = 2) {
        if (AnimationManager.shouldSkipAnimation()) return
        val scaleX = PropertyValuesHolder.ofFloat("scaleX", 1f, 1.15f, 1f)
        val scaleY = PropertyValuesHolder.ofFloat("scaleY", 1f, 1.15f, 1f)
        val alpha = PropertyValuesHolder.ofFloat("alpha", 1f, 0.7f, 1f)
        ObjectAnimator.ofPropertyValuesHolder(view, scaleX, scaleY, alpha).apply {
            this.duration = duration; this.repeatCount = repeatCount
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
    }

    fun pulseInfinite(view: View, duration: Long = AnimationManager.Duration.SLOW): ObjectAnimator {
        if (AnimationManager.shouldSkipAnimation()) return ObjectAnimator.ofFloat(view, "alpha", 1f).apply { start() }
        val scaleX = PropertyValuesHolder.ofFloat("scaleX", 1f, 1.1f, 1f)
        val scaleY = PropertyValuesHolder.ofFloat("scaleY", 1f, 1.1f, 1f)
        return ObjectAnimator.ofPropertyValuesHolder(view, scaleX, scaleY).apply {
            this.duration = duration; this.repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
    }

    fun bounceIn(view: View, duration: Long = AnimationManager.getBounceInDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { view.visibility = View.VISIBLE; onComplete?.invoke(); return }
        view.apply { scaleX = 0f; scaleY = 0f; alpha = 0f; visibility = View.VISIBLE }
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat("scaleX", 0f, 1.15f),
            PropertyValuesHolder.ofFloat("scaleY", 0f, 1.15f),
            PropertyValuesHolder.ofFloat("alpha", 0f, 1f)
        ).apply {
            this.duration = (duration * 0.6).toLong()
            interpolator = OvershootInterpolator(2f)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    ObjectAnimator.ofPropertyValuesHolder(
                        view,
                        PropertyValuesHolder.ofFloat("scaleX", 1.15f, 1f),
                        PropertyValuesHolder.ofFloat("scaleY", 1.15f, 1f)
                    ).apply {
                        this.duration = (duration * 0.4).toLong()
                        interpolator = AccelerateDecelerateInterpolator()
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) { onComplete?.invoke() }
                        })
                        start()
                    }
                }
            })
            start()
        }
    }

    fun successAnimation(view: View, duration: Long = AnimationManager.Duration.NORMAL, onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { view.visibility = View.VISIBLE; onComplete?.invoke(); return }
        view.apply { scaleX = 0f; scaleY = 0f; rotation = -180f; alpha = 0f; visibility = View.VISIBLE }
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat("scaleX", 0f, 1.2f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0f, 1.2f, 1f),
            PropertyValuesHolder.ofFloat("rotation", -180f, 0f),
            PropertyValuesHolder.ofFloat("alpha", 0f, 1f)
        ).apply {
            this.duration = duration; interpolator = OvershootInterpolator(1.5f)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { onComplete?.invoke() }
            })
            start()
        }
    }

    fun errorAnimation(view: View, duration: Long = AnimationManager.Duration.FAST, onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { onComplete?.invoke(); return }
        ObjectAnimator.ofFloat(view, "translationX", 0f, -10f, 10f, -10f, 10f, 0f).apply {
            this.duration = duration; this.repeatCount = 4; interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { view.translationX = 0f; onComplete?.invoke() }
            })
            start()
        }
    }

    fun warningAnimation(view: View, duration: Long = AnimationManager.Duration.SLOW, blinkCount: Int = 3) {
        if (AnimationManager.shouldSkipAnimation()) return
        ObjectAnimator.ofFloat(view, "alpha", 1f, 0.3f, 1f).apply {
            this.duration = duration / blinkCount; this.repeatCount = blinkCount - 1
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
    }
}
