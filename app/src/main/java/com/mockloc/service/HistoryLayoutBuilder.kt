package com.mockloc.service

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mockloc.R
import com.mockloc.data.db.HistoryLocation

class HistoryLayoutBuilder(
    private val context: Context,
    private val themedContext: Context,
    private val primaryColor: Int,
    private val textPrimary: Int,
    private val textSecondary: Int,
    private val textHint: Int,
    private val surface: Int,
    private val surfaceVariant: Int,
    private val divider: Int
) {

    var recyclerView: RecyclerView? = null
        private set
    var searchEditText: EditText? = null
        private set
    var noRecordText: TextView? = null
        private set
    var adapter: FloatingHistoryAdapter? = null
        private set

    @SuppressLint("ClickableViewAccessibility")
    fun createLayout(
        onItemClick: (HistoryLocation) -> Unit,
        onSearchFocusEnabled: () -> Unit,
        onSearchFocusDisabled: () -> Unit,
        onSearchTextChanged: (String) -> Unit,
        onCloseClicked: () -> Unit
    ): View {
        val density = context.resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }

        val container = DragLinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(surface)
                cornerRadius = 10f * density
                setStroke(dp(3), divider)
            }
            background = bg
            setPadding(dp(3), dp(3), dp(3), dp(3))

            val screenWidth = context.resources.displayMetrics.widthPixels
            layoutParams = FrameLayout.LayoutParams(
                (screenWidth * 0.9).toInt(),
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val topBar = createTopBar(dp, onSearchFocusEnabled, onSearchFocusDisabled, onSearchTextChanged, onCloseClicked)
        container.addView(topBar)

        val contentLayout = createContentLayout(dp, onItemClick)
        container.addView(contentLayout)

        container.dragExcludeView = contentLayout

        return container
    }

    private fun createTopBar(
        dp: (Int) -> Int,
        onSearchFocusEnabled: () -> Unit,
        onSearchFocusDisabled: () -> Unit,
        onSearchTextChanged: (String) -> Unit,
        onCloseClicked: () -> Unit
    ): LinearLayout {
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40)
            )
        }

        searchEditText = EditText(themedContext).apply {
            hint = context.getString(R.string.floating_search_history_hint)
            textSize = 14f
            setTextColor(textPrimary)
            setHintTextColor(textHint)
            setSingleLine(true)
            setPadding(dp(8), 0, dp(8), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(surfaceVariant)
                cornerRadius = 8f * density
                setStroke(dp(1), divider)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(32)).apply {
                weight = 1f
                leftMargin = dp(4)
            }
            val searchIcon = ContextCompat.getDrawable(context, R.drawable.ic_search)
            searchIcon?.setBounds(0, 0, dp(16), dp(16))
            setCompoundDrawables(searchIcon, null, null, null)
        }.also { topBar.addView(it) }

        val btnClose = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            background = null
            setColorFilter(textSecondary)
            contentDescription = context.getString(R.string.desc_close)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        }.also { topBar.addView(it) }

        setupSearchEvents(onSearchFocusEnabled, onSearchFocusDisabled, onSearchTextChanged)

        btnClose.setOnClickListener {
            onSearchFocusDisabled()
            searchEditText?.setText("")
            searchEditText?.clearFocus()
            onCloseClicked()
        }

        return topBar
    }

    private val density: Float
        get() = context.resources.displayMetrics.density

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSearchEvents(
        onSearchFocusEnabled: () -> Unit,
        onSearchFocusDisabled: () -> Unit,
        onSearchTextChanged: (String) -> Unit
    ) {
        searchEditText?.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                onSearchFocusEnabled()
                v.post {
                    v.requestFocus()
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
                }
            }
            false
        }

        searchEditText?.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                onSearchFocusEnabled()
            } else {
                onSearchFocusDisabled()
            }
        }

        searchEditText?.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                onSearchTextChanged(s?.toString()?.trim() ?: "")
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }

    private fun createContentLayout(
        dp: (Int) -> Int,
        onItemClick: (HistoryLocation) -> Unit
    ): FrameLayout {
        val contentLayout = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(430)
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(4)
                leftMargin = dp(4)
                rightMargin = dp(4)
            }
        }

        noRecordText = TextView(context).apply {
            text = context.getString(R.string.floating_no_history)
            textSize = 15f
            setTextColor(ContextCompat.getColor(themedContext, R.color.text_hint))
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(60), dp(16), dp(60))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            minimumWidth = (context.resources.displayMetrics.widthPixels * 0.85).toInt()
        }.also { contentLayout.addView(it) }

        adapter = FloatingHistoryAdapter(
            onItemClick = onItemClick,
            context = themedContext
        )

        recyclerView = RecyclerView(context).apply {
            visibility = View.VISIBLE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            layoutManager = LinearLayoutManager(context)
            this.adapter = this@HistoryLayoutBuilder.adapter
            setHasFixedSize(true)
            itemAnimator = DefaultItemAnimator().apply {
                addDuration = com.mockloc.core.animation.AnimationManager.getFadeInDuration()
                removeDuration = com.mockloc.core.animation.AnimationManager.getFadeOutDuration()
            }
            isClickable = true
            isFocusable = false
            minimumHeight = dp(300)
            minimumWidth = (context.resources.displayMetrics.widthPixels * 0.85).toInt()
        }.also { contentLayout.addView(it) }

        return contentLayout
    }
}
