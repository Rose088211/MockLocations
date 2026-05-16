package com.mockloc.data.di

import androidx.room.Room
import com.mockloc.data.db.AppDatabase
import com.mockloc.data.db.FavoriteLocationDao
import com.mockloc.data.db.HistoryLocationDao
import com.mockloc.data.db.SavedRouteDao
import com.mockloc.data.db.SearchHistoryDao
import org.koin.dsl.module

val databaseModule = module {
    single {
        Room.databaseBuilder(
            get<android.app.Application>(),
            AppDatabase::class.java,
            "mock_location_db"
        )
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .build()
    }

    single<SearchHistoryDao> { get<AppDatabase>().searchHistoryDao() }
    single<HistoryLocationDao> { get<AppDatabase>().historyLocationDao() }
    single<FavoriteLocationDao> { get<AppDatabase>().favoriteLocationDao() }
    single<SavedRouteDao> { get<AppDatabase>().savedRouteDao() }
}
