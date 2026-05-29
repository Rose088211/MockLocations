package com.mockloc.service

import android.os.Parcelable
import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mockloc.R
import com.mockloc.data.db.HistoryLocation
import com.mockloc.data.repository.LocationRepository
import com.mockloc.util.UIFeedbackHelper
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

class HistoryWindowController(
    private val context: Context,
    private val service: LocationService,
    private val windowManager: android.view.WindowManager,
    private val windowParams: android.view.WindowManager.LayoutParams,
    private val onSwitchToJoystick: () -> Unit,
    private val onSwitchToMap: () -> Unit,
    private val onHistorySelected: (location: HistoryLocation) -> Unit,
    private val locationRepository: LocationRepository,
    private val serviceScope: kotlinx.coroutines.CoroutineScope
) : WindowController {

    override var rootView: View? = null
        private set

    override var isInitialized: Boolean = false
        private set

    override var isVisible: Boolean = false
        private set
    override val windowType: WindowType = WindowType.HISTORY

    private var recyclerView: RecyclerView? = null
    private var searchEditText: EditText? = null
    private var noRecordText: TextView? = null
    private var adapter: FloatingHistoryAdapter? = null

    private var allRecords: List<HistoryLocation> = emptyList()

    private var pendingScrollState: Parcelable? = null

    private lateinit var themedContext: Context

    private var primaryColor: Int = 0
    private var textPrimary: Int = 0
    private var textSecondary: Int = 0
    private var textHint: Int = 0
    private var surface: Int = 0
    private var surfaceVariant: Int = 0
    private var divider: Int = 0

    override fun initialize() {
        if (isInitialized) return

        try {
            themedContext = com.mockloc.util.ThemeUtils.createThemedContext(context).first
            initColors()
            createHistoryLayout()
            isInitialized = true
            Timber.d("HistoryWindowController initialized")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize HistoryWindowController")
        }
    }

    override fun show() {
        if (!isInitialized) {
            initialize()
        }

        isVisible = true
        refreshHistory()
        Timber.d("History window shown")
    }

    override fun hide() {
        isVisible = false
        searchEditText?.clearFocus()
        // 释放视图引用，防止 View.mContext 泄漏
        adapter = null
        recyclerView = null
        searchEditText = null
        noRecordText = null
        rootView = null
        isInitialized = false
        Timber.d("History window hidden, views released")
    }

    override fun destroy() {
        adapter = null
        recyclerView = null
        searchEditText = null
        noRecordText = null
        rootView = null
        isInitialized = false
        isVisible = false
        Timber.d("HistoryWindowController destroyed")
    }

    private fun initColors() {
        primaryColor = ContextCompat.getColor(themedContext, R.color.primary)
        textPrimary = ContextCompat.getColor(themedContext, R.color.text_primary)
        textSecondary = ContextCompat.getColor(themedContext, R.color.text_secondary)
        textHint = ContextCompat.getColor(themedContext, R.color.text_hint)
        surface = ContextCompat.getColor(themedContext, R.color.surface)
        surfaceVariant = ContextCompat.getColor(themedContext, R.color.surface_variant)
        divider = ContextCompat.getColor(themedContext, R.color.divider)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createHistoryLayout() {
        val layoutBuilder = HistoryLayoutBuilder(
            context, themedContext,
            primaryColor, textPrimary, textSecondary, textHint, surface, surfaceVariant, divider
        )

        rootView = layoutBuilder.createLayout(
            onItemClick = { record ->
                Timber.d("History item clicked: ${record.name}")
                searchEditText?.setText("")
                searchEditText?.clearFocus()
                onHistorySelected(record)
                UIFeedbackHelper.showToast(context, context.getString(R.string.toast_location_updated_with_name, record.name))
                onSwitchToJoystick()
            },
            onSearchFocusEnabled = { enableSearchFocus(windowManager, windowParams) },
            onSearchFocusDisabled = { disableSearchFocus(windowManager, windowParams) },
            onSearchTextChanged = { text ->
                if (text.isEmpty()) {
                    showHistoryList(allRecords)
                } else {
                    val filtered = allRecords.filter {
                        it.name.contains(text, true) || it.address.contains(text, true)
                    }
                    showHistoryList(filtered)
                }
            },
            onCloseClicked = {
                disableSearchFocus(windowManager, windowParams)
                searchEditText?.setText("")
                searchEditText?.clearFocus()
                onSwitchToJoystick()
            }
        )

        recyclerView = layoutBuilder.recyclerView
        searchEditText = layoutBuilder.searchEditText
        noRecordText = layoutBuilder.noRecordText
        adapter = layoutBuilder.adapter
    }

    private fun showHistoryList(records: List<HistoryLocation>) {
        adapter?.submitList(records)

        if (records.isEmpty()) {
            noRecordText?.visibility = View.VISIBLE
            recyclerView?.visibility = View.GONE
        } else {
            noRecordText?.visibility = View.GONE
            recyclerView?.visibility = View.VISIBLE
        }
    }

    fun refreshHistory() {
        serviceScope.launch {
            try {
                allRecords = locationRepository.getAllHistory()
                withContext(Dispatchers.Main) {
                    showHistoryList(allRecords)
                    pendingScrollState?.let { state ->
                        recyclerView?.layoutManager?.onRestoreInstanceState(state)
                        pendingScrollState = null
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to load history records")
            }
        }
    }

    fun saveScrollState(): Parcelable? = recyclerView?.layoutManager?.onSaveInstanceState()

    fun restoreScrollState(state: Parcelable?) {
        state ?: return
        pendingScrollState = state
    }
}
