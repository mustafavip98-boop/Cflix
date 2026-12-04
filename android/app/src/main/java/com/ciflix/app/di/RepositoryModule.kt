package com.ciflix.app.di

import com.ciflix.app.data.repository.CloudStreamRepositoryImpl
import com.ciflix.app.data.repository.LocalLibraryRepositoryImpl
import com.ciflix.app.data.repository.LocalPluginRepositoryImpl
import com.ciflix.app.data.repository.SettingsRepositoryImpl
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.domain.repository.PluginRepository
import com.ciflix.app.domain.repository.SettingsRepository
import com.ciflix.app.update.AndroidApkPlatformBridge
import com.ciflix.app.update.ApkPlatformBridge
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPluginRepository(impl: LocalPluginRepositoryImpl): PluginRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: LocalLibraryRepositoryImpl): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindCloudStreamRepository(impl: CloudStreamRepositoryImpl): CloudStreamRepository

    @Binds
    @Singleton
    abstract fun bindApkPlatformBridge(impl: AndroidApkPlatformBridge): ApkPlatformBridge
}
