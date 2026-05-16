package com.mockloc.core.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AnimationUtils
import com.mockloc.R

object TransitionAnimator {

    fun fadeIn(view: View, duration: Long = AnimationManager.getFadeInDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) {
            view.alpha = 1f; view.visibility = View.VISIBLE; onComplete?.invoke(); return
        }
        if (view.alpha != 0f) view.alpha = 0f
        view.visibility = View.VISIBLE
        ObjectAnimator.ofFloat(view, "alpha", 0f, 1f).apply {
            this.duration = duration
            interpolator = android.view.animation.DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { view.alpha = 1f; onComplete?.invoke() }
                override fun onAnimationCancel(animation: Animator) { view.alpha = 1f }
            })
            start()
        }
    }

    fun fadeOut(view: View, duration: Long = AnimationManager.getFadeOutDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) {
            view.visibility = View.GONE; view.alpha = 0f; onComplete?.invoke(); return
        }
        ObjectAnimator.ofFloat(view, "alpha", 1f, 0f).apply {
            this.duration = duration
            interpolator = android.view.animation.AccelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { view.visibility = View.GONE; view.alpha = 0f; onComplete?.invoke() }
                override fun onAnimationCancel(animation: Animator) { view.visibility = View.GONE; view.alpha = 0f }
            })
            start()
        }
    }

    fun fadeInSafe(view: View, duration: Long = AnimationManager.getFadeInDuration(), onComplete: (() -> Unit)? = null) {
        if (view.visibility == View.VISIBLE && view.alpha == 1f) { onComplete?.invoke(); return }
        fadeIn(view, duration, onComplete)
    }

    fun fadeOutSafe(view: View, duration: Long = AnimationManager.getFadeOutDuration(), onComplete: (() -> Unit)? = null) {
        if (view.visibility == View.GONE || view.alpha == 0f) { onComplete?.invoke(); return }
        fadeOut(view, duration, onComplete)
    }

    fun fadeInWithXml(view: View) {
        val animation = AnimationUtils.loadAnimation(view.context, R.anim.fade_in)
        view.startAnimation(animation); view.visibility = View.VISIBLE
    }

    fun fadeOutWithXml(view: View, onComplete: (() -> Unit)? = null) {
        val animation = AnimationUtils.loadAnimation(view.context, R.anim.fade_out).apply {
            setAnimationListener(object : android.view.animation.Animation.AnimationListener {
                override fun onAnimationStart(animation: android.view.animation.Animation?) {}
                override fun onAnimationEnd(animation: android.view.animation.Animation?) { view.visibility = View.GONE; onComplete?.invoke() }
                override fun onAnimationRepeat(animation: android.view.animation.Animation?) {}
            })
        }
        view.startAnimation(animation)
    }

    fun slideUp(view: View, duration: Long = 300) {
        view.translationY = view.height.toFloat(); view.visibility = View.VISIBLE
        ObjectAnimator.ofFloat(view, "translationY", view.height.toFloat(), 0f).apply {
            this.duration = duration; interpolator = AccelerateDecelerateInterpolator(); start()
        }
    }

    fun slideDown(view: View, duration: Long = 300, onComplete: (() -> Unit)? = null) {
        ObjectAnimator.ofFloat(view, "translationY", 0f, view.height.toFloat()).apply {
            this.duration = duration; interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { view.visibility = View.GONE; view.translationY = 0f; onComplete?.invoke() }
            })
            start()
        }
    }

    enum class SlideDirection { TOP, BOTTOM, LEFT, RIGHT }

    fun slideIn(view: View, direction: SlideDirection = SlideDirection.BOTTOM,
                duration: Long = AnimationManager.getSlideInDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { view.visibility = View.VISIBLE; onComplete?.invoke(); return }
        val distance = when (direction) {
            SlideDirection.TOP -> -view.height.toFloat()
            SlideDirection.BOTTOM -> view.height.toFloat()
            SlideDirection.LEFT -> -view.width.toFloat()
            SlideDirection.RIGHT -> view.width.toFloat()
        }
        view.apply {
            when (direction) {
                SlideDirection.TOP, SlideDirection.BOTTOM -> translationY = distance
                SlideDirection.LEFT, SlideDirection.RIGHT -> translationX = distance
            }
            alpha = 0f; visibility = View.VISIBLE
        }
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            when (direction) {
                SlideDirection.TOP, SlideDirection.BOTTOM -> PropertyValuesHolder.ofFloat("translationY", distance, 0f)
                else -> PropertyValuesHolder.ofFloat("translationX", distance, 0f)
            },
            PropertyValuesHolder.ofFloat("alpha", 0f, 1f)
        ).apply {
            this.duration = duration; interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { onComplete?.invoke() }
            })
            start()
        }
    }

    fun slideOut(view: View, direction: SlideDirection = SlideDirection.BOTTOM,
                 duration: Long = AnimationManager.getSlideOutDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { view.visibility = View.GONE; onComplete?.invoke(); return }
        val distance = when (direction) {
            SlideDirection.TOP -> -view.height.toFloat()
            SlideDirection.BOTTOM -> view.height.toFloat()
            SlideDirection.LEFT -> -view.width.toFloat()
            SlideDirection.RIGHT -> view.width.toFloat()
        }
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            when (direction) {
                SlideDirection.TOP, SlideDirection.BOTTOM -> PropertyValuesHolder.ofFloat("translationY", 0f, distance)
                else -> PropertyValuesHolder.ofFloat("translationX", 0f, distance)
            },
            PropertyValuesHolder.ofFloat("alpha", 1f, 0f)
        ).apply {
            this.duration = duration; interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { view.visibility = View.GONE; onComplete?.invoke() }
            })
            start()
        }
    }
}
