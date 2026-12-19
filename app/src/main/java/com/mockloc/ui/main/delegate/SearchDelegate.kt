package com.mockloc.ui.main.delegate

import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import com.mockloc.data.search.PoiSearchHelper
import com.mockloc.ui.main.MainViewModel
import com.mockloc.ui.main.MapViewModel
import com.mockloc.ui.search.SearchResultAdapter
import com.mockloc.core.animation.AnimationManager
import timber.log.Timber

class SearchDelegate(
    private val fragment: Fragment,
    private val viewModel: MainViewModel,
    private val mapViewModel: MapViewModel,
    private val binding: FragmentMainBinding
) {
    
    private lateinit var searchAdapter: SearchResultAdapter
    private var isSearchResultVisible = false
    
    private val searchTextWatcher = object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: android.text.Editable?) {
            updateClearButtonVisibility()
        }
    }
    
    fun init() {
        initSearchAdapter()
        setupSearchListeners()
    }
    
    private fun initSearchAdapter() {
        searchAdapter = SearchResultAdapter { poi ->
            viewModel.selectSearchResult(poi, mapViewModel)
            binding.searchEdit.setText(poi.name)
            binding.searchEdit.setSelection(binding.searchEdit.text.length)
        }
        
        binding.searchResultList.apply {
            layoutManager = LinearLayoutManager(fragment.requireContext())
            adapter = searchAdapter
        }
    }
    
    private fun setupSearchListeners() {
        binding.searchEdit.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                val query = binding.searchEdit.text.toString()
                if (query.isNotEmpty()) {
                    val center = mapViewModel.mapState.value.currentLocation ?: onGetSearchCenter?.invoke()
                    
                    if (center != null) {
                        viewModel.searchPlaces(query, center.latitude, center.longitude)
                        hideKeyboard()
                    } else {
                        com.mockloc.util.UIFeedbackHelper.showToast(
                            fragment.requireContext(),
                            fragment.getString(R.string.cannot_get_current_location)
                        )
                    }
                }
                true
            } else {
                false
            }
        }
        
        binding.searchClearBtn.setOnClickListener {
            clearSearch()
        }
        
        binding.searchEdit.addTextChangedListener(searchTextWatcher)
        
        binding.searchEdit.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                viewModel.hideSearchResults()
            } else {
                val textLength = binding.searchEdit.text.length
                if (textLength > 0) {
                    binding.searchEdit.setSelection(textLength)
                }
            }
        }
    }
    
    var onGetSearchCenter: (() -> com.amap.api.maps.model.LatLng?)? = null
    
    private fun hideKeyboard() {
        val imm = fragment.requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(binding.searchEdit.windowToken, 0)
    }
    
    fun getSearchAdapter(): SearchResultAdapter = searchAdapter
    
    fun updateResults(results: List<PoiSearchHelper.PlaceItem>) {
        searchAdapter.submitList(results)
        if (results.isNotEmpty()) {
            showSearchResults()
        } else {
            hideSearchResults()
        }
    }
    
    private fun showSearchResults() {
        if (!isSearchResultVisible) {
            binding.searchResultContainer.visibility = View.VISIBLE
            binding.searchResultList.animate().cancel()
            AnimationManager.fadeIn(binding.searchResultList, 250)
            isSearchResultVisible = true
            val radius = 16f * fragment.resources.displayMetrics.density
            binding.searchResultList.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(ContextCompat.getColor(fragment.requireContext(), R.color.glass_surface))
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, radius, radius, radius, radius)
            }
        }
    }
    
    fun hideSearchResults() {
        if (isSearchResultVisible) {
            binding.searchResultList.animate().cancel()
            AnimationManager.fadeOut(binding.searchResultList, 200) {
                binding.searchResultContainer.visibility = View.GONE
            }
            isSearchResultVisible = false
        }
    }
    
    private fun clearSearch() {
        binding.searchEdit.removeTextChangedListener(searchTextWatcher)
        
        binding.searchEdit.setText("")
        binding.searchEdit.clearFocus()
        viewModel.hideSearchResults()
        
        binding.searchClearBtn.visibility = View.GONE
        
        binding.searchEdit.addTextChangedListener(searchTextWatcher)
        
        com.mockloc.util.UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_search_cleared))
    }
    
    fun updateClearButtonVisibility() {
        val hasText = binding.searchEdit.text.isNotEmpty()
        val hasResults = isSearchResultVisible
        
        binding.searchClearBtn.visibility = if (hasText || hasResults) View.VISIBLE else View.GONE
    }
}
