package com.mockloc.data.di

import com.mockloc.data.repository.FavoriteRepository
import com.mockloc.data.repository.LocationRepository
import com.mockloc.data.repository.RouteRepository
import com.mockloc.data.repository.SearchRepository
import com.mockloc.data.search.PoiSearchHelper
import com.mockloc.core.service.LocationServiceConnector
import com.mockloc.ui.main.MainViewModel
import com.mockloc.ui.main.MapViewModel
import com.mockloc.ui.main.SimulationViewModel
import com.mockloc.ui.main.RouteViewModel
import com.mockloc.ui.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val repositoryModule = module {
    single { PoiSearchHelper(get<android.app.Application>()) }
    single { SearchRepository(get(), get()) }
    single { LocationRepository(get(), get()) }
    single { FavoriteRepository(get()) }
    single { RouteRepository(get()) }

    single { LocationServiceConnector(get<android.app.Application>()) }

    // ✅ 修复 H3：MainViewModel 通过构造函数注入 Repository
    viewModel { MainViewModel(get(), get(), get()) }
    viewModel { MapViewModel(get<android.app.Application>(), get()) }
    viewModel { SimulationViewModel(get<android.app.Application>(), get()) }
    viewModel { RouteViewModel(get<android.app.Application>(), get(), get()) }
    viewModel { SettingsViewModel(get()) }
}
