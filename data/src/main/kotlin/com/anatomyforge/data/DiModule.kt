package com.anatomyforge.data

import android.content.Context
import androidx.room.Room
import com.anatomyforge.domain.AnatomyRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 第三方类型用 @Provides，自有实现用 @Binds，装配只写这一处。 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AnatomyDatabase =
        Room.databaseBuilder(context, AnatomyDatabase::class.java, RoomContracts.DB_NAME)
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun userDataDao(db: AnatomyDatabase): UserDataDao = db.userDataDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun anatomyRepository(impl: AnatomyRepositoryImpl): AnatomyRepository
}
