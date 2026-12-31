package com.bili.core.data.di

import android.content.Context
import com.bili.core.network.AccountApi
import com.bili.core.network.BiliApi
import com.bili.core.network.BiliHttpClient
import com.bili.core.network.CookieStore
import com.bili.core.network.LiveApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideCookieStore(@ApplicationContext context: Context): CookieStore = CookieStore(context)

    @Provides
    @Singleton
    fun provideBiliHttpClient(
        @ApplicationContext context: Context,
        cookies: CookieStore,
    ): BiliHttpClient = BiliHttpClient(context, cookies)

    @Provides
    @Singleton
    fun provideBiliApi(http: BiliHttpClient): BiliApi = BiliApi(http)

    @Provides
    @Singleton
    fun provideAccountApi(http: BiliHttpClient): AccountApi = AccountApi(http)

    @Provides
    @Singleton
    fun provideLiveApi(http: BiliHttpClient): LiveApi = LiveApi(http)
}
