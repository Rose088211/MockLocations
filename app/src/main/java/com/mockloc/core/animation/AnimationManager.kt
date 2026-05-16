package com.mockloc.core.animation

import android.content.Context
import android.provider.Settings
import android.view.View

object AnimationManager {

    private var animationScale: Float = 1.0f
    private var animationsEnabled: Boolean = true

    object Duration {
        const val INSTANT = 0L
        const val FAST = 150L
        const val NORMAL = 250L
        const val SLOW = 400L
        const val VERY_SLOW = 600L
        const val BUTTON_PRESS = FAST
        const val FADE_IN = NORMAL
        const val FADE_OUT = FAST
        const val SLIDE_IN = NORMAL
        const val SLIDE_OUT = FAST
        const val BOUNCE_IN = VERY_SLOW
        const val LIST_ITEM_STAGGER = 50L
    }

    fun initialize(context: Context) {
        detectSystemAnimationScale(context)
        checkReducedMotion(context)
    }

    private fun detectSystemAnimationScale(context: Context) {
        try {
            val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
            animationScale = scale.coerceIn(0f, 10f)
        } catch (e: Exception) { animationScale = 1.0f }
    }

    private fun checkReducedMotion(context: Context) {
        try {
            val reducedMotion = Settings.Secure.getInt(context.contentResolver, "reduce_animations", 0) == 1
            val transitionScale = Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
            animationsEnabled = !reducedMotion && transitionScale > 0f
        } catch (e: Exception) { animationsEnabled = true }
    }

    fun getAdjustedDuration(baseDuration: Long): Long {
        if (!animationsEnabled) return 0L
        return (baseDuration * animationScale).toLong()
    }

    fun getFadeInDuration(): Long = getAdjustedDuration(Duration.FADE_IN)
    fun getFadeOutDuration(): Long = getAdjustedDuration(Duration.FADE_OUT)
    fun getButtonPressDuration(): Long = getAdjustedDuration(Duration.BUTTON_PRESS)
    fun getSlideInDuration(): Long = getAdjustedDuration(Duration.SLIDE_IN)
    fun getSlideOutDuration(): Long = getAdjustedDuration(Duration.SLIDE_OUT)
    fun getBounceInDuration(): Long = getAdjustedDuration(Duration.BOUNCE_IN)
    fun getListItemStaggerDelay(): Long = getAdjustedDuration(Duration.LIST_ITEM_STAGGER)

    fun shouldSkipAnimation(): Boolean = !animationsEnabled || animationScale == 0f
    fun isReducedMotionEnabled(): Boolean = !animationsEnabled
    fun getAnimationScale(): Float = animationScale
    fun setAnimationsEnabled(enabled: Boolean) { animationsEnabled = enabled }
    fun setAnimationScale(scale: Float) { animationScale = scale.coerceIn(0f, 10f) }
    fun resetToSystemDefaults(context: Context) { initialize(context) }

    // ── 门面委托 ──────────────────────────────────────────────

    fun fadeIn(view: View, duration: Long = getFadeInDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.fadeIn(view, duration, onComplete)

    fun fadeOut(view: View, duration: Long = getFadeOutDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.fadeOut(view, duration, onComplete)

    fun fadeInSafe(view: View, duration: Long = getFadeInDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.fadeInSafe(view, duration, onComplete)

    fun fadeOutSafe(view: View, duration: Long = getFadeOutDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.fadeOutSafe(view, duration, onComplete)

    fun fadeInWithXml(view: View) = TransitionAnimator.fadeInWithXml(view)
    fun fadeOutWithXml(view: View, onComplete: (() -> Unit)? = null) = TransitionAnimator.fadeOutWithXml(view, onComplete)

    fun slideUp(view: View, duration: Long = 300) = TransitionAnimator.slideUp(view, duration)
    fun slideDown(view: View, duration: Long = 300, onComplete: (() -> Unit)? = null) = TransitionAnimator.slideDown(view, duration, onComplete)

    fun slideIn(view: View, direction: TransitionAnimator.SlideDirection = TransitionAnimator.SlideDirection.BOTTOM,
                duration: Long = getSlideInDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.slideIn(view, direction, duration, onComplete)

    fun slideOut(view: View, direction: TransitionAnimator.SlideDirection = TransitionAnimator.SlideDirection.BOTTOM,
                 duration: Long = getSlideOutDuration(), onComplete: (() -> Unit)? = null) =
        TransitionAnimator.slideOut(view, direction, duration, onComplete)

    fun pulse(view: View, duration: Long = Duration.NORMAL, repeatCount: Int = 2) =
        FeedbackAnimator.pulse(view, duration, repeatCount)

    fun pulseInfinite(view: View, duration: Long = Duration.SLOW) =
        FeedbackAnimator.pulseInfinite(view, duration)

    fun bounceIn(view: View, duration: Long = getBounceInDuration(), onComplete: (() -> Unit)? = null) =
        FeedbackAnimator.bounceIn(view, duration, onComplete)

    fun successAnimation(view: View, duration: Long = Duration.NORMAL, onComplete: (() -> Unit)? = null) =
        FeedbackAnimator.successAnimation(view, duration, onComplete)

    fun errorAnimation(view: View, duration: Long = Duration.FAST, onComplete: (() -> Unit)? = null) =
        FeedbackAnimator.errorAnimation(view, duration, onComplete)

    fun warningAnimation(view: View, duration: Long = Duration.SLOW, blinkCount: Int = 3) =
        FeedbackAnimator.warningAnimation(view, duration, blinkCount)

    fun buttonPress(view: View) = MiscAnimator.buttonPress(view)
    fun buttonRelease(view: View) = MiscAnimator.buttonRelease(view)
    fun addClickAnimation(view: View, onClick: (View) -> Unit) = MiscAnimator.addClickAnimation(view, onClick)
    fun rotate(view: View, fromDegrees: Float = 0f, toDegrees: Float = 360f, duration: Long = 1000, repeatCount: Int = 0) =
        MiscAnimator.rotate(view, fromDegrees, toDegrees, duration, repeatCount)

    fun animateNumberChange(textView: android.widget.TextView, newValue: String, duration: Long = Duration.FAST) =
        MiscAnimator.animateNumberChange(textView, newValue, duration)

    fun scaleFadeIn(view: View, duration: Long = getFadeInDuration(), onComplete: (() -> Unit)? = null) =
        MiscAnimator.scaleFadeIn(view, duration, onComplete)
}
