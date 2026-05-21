package com.mockloc.service

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mockloc.data.repository.SearchRepository
import timber.log.Timber

class FloatingSearchDelegate(
    private val context: Context,
    private val searchRepository: SearchRepository,
    private var textPrimary: Int,
    private val getSearchCenter: () -> Pair<Double, Double>?,
    private val onResultSelected: (lat: Double, lng: Double) -> Unit
) {

    var searchEditText: EditText? = null
        private set
    var searchScroll: ScrollView? = null
        private set
    var searchList: LinearLayout? = null
        private set

    fun bindViews(
        searchEditText: EditText,
        searchScroll: ScrollView,
        searchList: LinearLayout
    ) {
        this.searchEditText = searchEditText
        this.searchScroll = searchScroll
        this.searchList = searchList
    }

    fun updateColors(textPrimary: Int) {
        this.textPrimary = textPrimary
    }

    fun searchPoi(query: String) {
        Timber.d("Searching POI: $query")

        val center = getSearchCenter()
        searchRepository.searchPlace(
            keyword = query,
            centerLat = center?.first,
            centerLng = center?.second
        ) { results ->
            showSearchResults(results)
        }
    }

    private fun showSearchResults(results: List<com.mockloc.data.search.PoiSearchHelper.PlaceItem>) {
        Timber.d("showSearchResults called with ${results.size} items")
        searchList?.removeAllViews()

        if (results.isEmpty()) {
            Timber.d("No results, hiding search scroll")
            searchScroll?.visibility = View.GONE
            return
        }

        val searchListView = searchList ?: run {
            Timber.w("searchList is null, cannot show results")
            return
        }

        val maxResults = minOf(results.size, 10)
        val displayResults = results.take(maxResults)

        if (results.size > maxResults) {
            Timber.d("Limiting results from ${results.size} to $maxResults for better performance")
        }

        val density = context.resources.displayMetrics.density
        val paddingH = (12 * density).toInt()
        val paddingV = (10 * density).toInt()

        displayResults.forEach { result ->
            val item = TextView(context).apply {
                text = result.name
                textSize = 14f
                setTextColor(textPrimary)
                setPadding(paddingH, paddingV, paddingH, paddingV)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                try {
                    val typedValue = TypedValue()
                    context.theme.resolveAttribute(
                        android.R.attr.selectableItemBackground,
                        typedValue,
                        true
                    )
                    setBackgroundResource(typedValue.resourceId)
                } catch (e: Exception) {
                    Timber.w(e, "Failed to set ripple background, using fallback")
                    isClickable = true
                    isFocusable = true
                }
            }

            item.setOnClickListener {
                onResultSelected(result.lat, result.lng)
            }

            searchListView.addView(item)
            Timber.d("Added search result item: ${result.name}")
        }

        searchScroll?.visibility = View.VISIBLE
        Timber.d("Search scroll visibility set to VISIBLE")
    }

    fun hideSearchResults() {
        searchScroll?.visibility = View.GONE
    }

    fun clearSearch() {
        searchScroll?.visibility = View.GONE
        searchEditText?.setText("")
        searchEditText?.clearFocus()
    }
}
