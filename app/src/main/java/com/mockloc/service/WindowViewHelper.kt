package com.mockloc.service

import android.view.View
import android.view.WindowManager
import timber.log.Timber

class WindowViewHelper(
    private val windowManager: WindowManager,
    private val windowParams: WindowManager.LayoutParams,
    private val animationHelper: WindowAnimationHelper
) {

    fun showControllerView(
        controller: WindowController,
        windowType: WindowType,
        allControllers: Map<WindowType, WindowController?>,
        onComplete: (WindowType) -> Unit
    ) {
        controller.show()
        val view = controller.rootView
        if (view != null) {
            val otherControllers = allControllers
                .filterKeys { it != windowType }
                .values
                .filterNotNull()
                .filter { it.rootView?.parent != null }

            if (view.parent != null) {
                view.visibility = View.VISIBLE
                view.alpha = 1f
                hideAndRemoveOthers(otherControllers)
                onComplete(windowType)
                return
            }

            if (otherControllers.isEmpty()) {
                view.alpha = 0f
                addViewSafe(view)
                setupDragHelper(view)
                animationHelper.fadeIn(view)
            } else {
                hideAndRemoveOthers(otherControllers)
                showViewWithDrag(view)
            }
            onComplete(windowType)
        }
    }

    private fun hideAndRemoveOthers(otherControllers: List<WindowController>) {
        otherControllers.forEach { other ->
            // 先保存 view 引用，因为 hide() 会将 rootView 置 null（释放泄漏引用）
            val view = other.rootView
            other.hide()
            view?.let {
                try {
                    windowManager.removeViewImmediate(it)
                    Timber.d("Removed and hid other view: $it")
                } catch (e: Exception) {
                    Timber.w(e, "Failed to remove other view")
                }
            }
        }
    }

    private fun showViewWithDrag(view: View) {
        view.alpha = 0f
        addViewSafe(view)
        setupDragHelper(view)
        animationHelper.fadeIn(view)
    }

    private fun setupDragHelper(view: View) {
        if (view is DragLinearLayout) {
            view.dragHelper.windowManager = windowManager
            view.dragHelper.windowParams = windowParams
        }
    }

    fun addViewSafe(view: View?) {
        if (view == null) {
            Timber.w("addViewSafe: view is null!")
            return
        }
        if (view.parent == null) {
            try {
                windowManager.addView(view, windowParams)
                Timber.d("addViewSafe: added view=$view")
            } catch (e: Exception) {
                Timber.w(e, "addView failed")
            }
        } else {
            Timber.w("addViewSafe: view already has parent")
        }
    }

    fun removeViewSafeImmediate(view: View?) {
        view ?: return
        if (view.parent != null) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: Exception) {
                Timber.w(e, "removeViewImmediate failed")
            }
        }
    }
}
