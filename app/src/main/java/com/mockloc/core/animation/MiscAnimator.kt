package com.mockloc.core.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AnimationUtils
import android.view.animation.OvershootInterpolator
import com.mockloc.R

object MiscAnimator {

    fun buttonPress(view: View) {
        view.startAnimation(AnimationUtils.loadAnimation(view.context, R.anim.btn_press))
    }

    fun buttonRelease(view: View) {
        view.startAnimation(AnimationUtils.loadAnimation(view.context, R.anim.btn_release))
    }

    fun addClickAnimation(view: View, onClick: (View) -> Unit) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> buttonPress(v)
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> buttonRelease(v)
            }
            false
        }
        view.setOnClickListener(onClick)
    }

    fun rotate(view: View, fromDegrees: Float = 0f, toDegrees: Float = 360f,
               duration: Long = 1000, repeatCount: Int = 0) {
        ObjectAnimator.ofFloat(view, "rotation", fromDegrees, toDegrees).apply {
            this.duration = duration; this.repeatCount = repeatCount
            interpolator = AccelerateDecelerateInterpolator(); start()
        }
    }

    fun animateNumberChange(textView: android.widget.TextView, newValue: String, duration: Long = AnimationManager.Duration.FAST) {
        if (AnimationManager.shouldSkipAnimation()) { textView.text = newValue; return }
        val currentAlpha = textView.alpha
        ObjectAnimator.ofFloat(textView, "alpha", currentAlpha, 0.7f, currentAlpha).apply {
            this.duration = duration; interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { textView.text = newValue; textView.alpha = 1f }
            })
            start()
        }
    }

    fun scaleFadeIn(view: View, duration: Long = AnimationManager.getFadeInDuration(), onComplete: (() -> Unit)? = null) {
        if (AnimationManager.shouldSkipAnimation()) { view.visibility = View.VISIBLE; view.alpha = 1f; onComplete?.invoke(); return }
        view.apply { scaleX = 0.8f; scaleY = 0.8f; alpha = 0f; visibility = View.VISIBLE }
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat("scaleX", 0.8f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0.8f, 1f),
            PropertyValuesHolder.ofFloat("alpha", 0f, 1f)
        ).apply {
            this.duration = duration; interpolator = OvershootInterpolator(1.2f)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { onComplete?.invoke() }
            })
            start()
        }
    }
}
