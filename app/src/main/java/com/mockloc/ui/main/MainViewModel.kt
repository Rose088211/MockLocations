package com.mockloc.ui.main

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amap.api.maps.model.LatLng
import com.mockloc.core.common.AppResult
import com.mockloc.data.repository.LocationRepository
import com.mockloc.data.repository.SearchRepository
import com.mockloc.data.search.PoiSearchHelper
import com.mockloc.util.PrefsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber

class MainViewModel(application: Application) : ViewModel() {

    private val context: Context = application.applicationContext

    data class SearchState(
        val query: String = "",
        val results: List<PoiSearchHelper.PlaceItem> = emptyList(),
        val isVisible: Boolean = false,
        val isLoading: Boolean = false
    )

    data class BottomSheetState(
        val isExpanded: Boolean = false,
        val selectedSpeedMode: String = "walk"
    )

    private val _searchState = MutableStateFlow(SearchState())
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    private val _bottomSheetState = MutableStateFlow(BottomSheetState())
    val bottomSheetState: StateFlow<BottomSheetState> = _bottomSheetState.asStateFlow()

    private val _favoriteResult = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val favoriteResult: SharedFlow<String> = _favoriteResult.asSharedFlow()

    private val locationRepository by lazy {
        LocationRepository(
            org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.HistoryLocationDao::class.java),
            org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.FavoriteLocationDao::class.java)
        )
    }
    private val searchRepository by lazy { SearchRepository(
        org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.SearchHistoryDao::class.java),
        PoiSearchHelper(application)
    ) }

    fun searchPlaces(query: String, centerLat: Double? = null, centerLng: Double? = null) {
        if (query.isBlank()) {
            _searchState.update { state ->
                state.copy(results = emptyList(), isVisible = false, isLoading = false)
            }
            return
        }

        _searchState.update { state ->
            state.copy(isLoading = true)
        }

        searchRepository.searchPlace(query, centerLat = centerLat, centerLng = centerLng) { results ->
            _searchState.update { state ->
                state.copy(
                    query = query,
                    results = results,
                    isVisible = results.isNotEmpty(),
                    isLoading = false
                )
            }
        }
    }

    fun hideSearchResults() {
        _searchState.update { state ->
            state.copy(isVisible = false)
        }
    }

    fun showSearchResults() {
        _searchState.update { state ->
            state.copy(isVisible = true)
        }
    }

    fun selectSearchResult(place: PoiSearchHelper.PlaceItem, mapViewModel: MapViewModel) {
        val latLng = LatLng(place.lat, place.lng)
        mapViewModel.selectPosition(latLng, moveCamera = true)
        mapViewModel.updateLocationInfo(latLng, place.name)
        hideSearchResults()

        saveToSearchHistory(place)
    }

    private fun saveToSearchHistory(place: PoiSearchHelper.PlaceItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = searchRepository.saveToSearchHistory(
                keyword = place.name,
                name = place.name,
                address = place.address,
                latitude = place.lat,
                longitude = place.lng
            )
            if (result is AppResult.Error) {
                Timber.e(result.exception, "Failed to save search history")
            }
        }
    }

    fun updateBottomSheetState(isExpanded: Boolean, speedMode: String? = null) {
        _bottomSheetState.update { state ->
            state.copy(
                isExpanded = isExpanded,
                selectedSpeedMode = speedMode ?: state.selectedSpeedMode
            )
        }
    }

    fun reverseGeocode(lat: Double, lng: Double, callback: (name: String, address: String) -> Unit) {
        searchRepository.reverseGeocode(lat, lng, callback)
    }

    suspend fun saveToHistory(name: String, address: String, latitude: Double, longitude: Double): AppResult<Int> {
        return locationRepository.saveToHistory(name, address, latitude, longitude)
    }

    suspend fun addToFavorite(name: String, address: String, latitude: Double, longitude: Double): Boolean {
        return locationRepository.addToFavorite(name, address, latitude, longitude)
            .getOrDefault(false)
    }

    suspend fun isFavorite(latitude: Double, longitude: Double): Boolean {
        return locationRepository.isFavorite(latitude, longitude)
    }

    fun saveToHistoryAsync(latitude: Double, longitude: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (resolvedName, resolvedAddress) = suspendCancellableCoroutine<Pair<String, String>> { cont ->
                    reverseGeocode(latitude, longitude) { name, fullAddress ->
                        if (cont.isActive) cont.resume(Pair(name, fullAddress)) {}
                    }
                }

                val name = if (resolvedName.isNotEmpty()) {
                    resolvedName
                } else {
                    val latDir = if (latitude >= 0) "N" else "S"
                    val lngDir = if (longitude >= 0) "E" else "W"
                    String.format("%.4f°%s, %.4f°%s", Math.abs(latitude), latDir, Math.abs(longitude), lngDir)
                }

                val result = saveToHistory(name, resolvedAddress, latitude, longitude)
                when (result) {
                    is AppResult.Success -> Timber.d("Total history records (after cleanup): ${result.data}")
                    is AppResult.Error -> Timber.e(result.exception, "Failed to save to history")
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to save to history")
            }
        }
    }

    fun addToFavoriteAsync(latitude: Double, longitude: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exists = isFavorite(latitude, longitude)
                if (exists) {
                    _favoriteResult.emit("该位置已在收藏中")
                    return@launch
                }

                val (name, fullAddress) = getAddressFromLocation(latitude, longitude)
                addToFavorite(name, fullAddress, latitude, longitude)
                _favoriteResult.emit("已添加到收藏")
            } catch (e: Exception) {
                Timber.e(e, "添加收藏失败")
                _favoriteResult.emit("添加收藏失败")
            }
        }
    }

    internal suspend fun getAddressFromLocation(latitude: Double, longitude: Double): Pair<String, String> {
        return try {
            val (name, fullAddress) = suspendCancellableCoroutine<Pair<String, String>> { cont ->
                reverseGeocode(latitude, longitude) { n, addr ->
                    if (cont.isActive) cont.resume(Pair(n, addr)) {}
                }
            }
            val displayName = if (name.isNotEmpty()) name else String.format("%.4f, %.4f", latitude, longitude)
            val displayAddress = if (fullAddress.isNotEmpty()) fullAddress else displayName
            Pair(displayName, displayAddress)
        } catch (e: Exception) {
            Timber.w(e, "逆地理编码失败")
            val fallback = String.format("%.4f, %.4f", latitude, longitude)
            Pair(fallback, fallback)
        }
    }

    override fun onCleared() {
        super.onCleared()
        Timber.d("MainViewModel cleared")
    }
}
