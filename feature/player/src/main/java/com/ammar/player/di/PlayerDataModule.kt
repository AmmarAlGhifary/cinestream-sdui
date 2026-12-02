package com.ammar.player.di

import com.ammar.player.data.PlaybackApi
import com.ammar.player.data.PlaybackRepositoryImpl
import com.ammar.player.domain.PlaybackRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerDataModule {

    @Binds
    @Singleton
    abstract fun bindPlaybackRepository(impl: PlaybackRepositoryImpl): PlaybackRepository

    companion object {
        /** On the app's one Retrofit, so it has the same backend address and session header. */
        @Provides
        @Singleton
        fun providePlaybackApi(retrofit: Retrofit): PlaybackApi = retrofit.create(PlaybackApi::class.java)
    }
}
