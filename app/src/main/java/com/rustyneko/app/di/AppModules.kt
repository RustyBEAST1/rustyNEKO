package com.rustyneko.app.di

import android.content.Context
import androidx.room.Room
import com.rustyneko.app.core.ApiConfig
import com.rustyneko.app.data.artwork.BetterPosterApi
import com.rustyneko.app.data.artwork.CinemetaApi
import com.rustyneko.app.data.local.DatabaseMigrations
import com.rustyneko.app.data.local.RustyNekoDatabase
import com.rustyneko.app.data.local.dao.AchievementDao
import com.rustyneko.app.data.local.dao.AiringScheduleDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CollectionDao
import com.rustyneko.app.data.local.dao.JournalDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.dao.ConnectedAccountDao
import com.rustyneko.app.data.local.dao.EpisodeProgressDao
import com.rustyneko.app.data.local.dao.FavouriteDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.SyncConflictDao
import com.rustyneko.app.data.local.dao.SyncHistoryDao
import com.rustyneko.app.data.local.dao.SyncStateDao
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.datastore.AndroidKeyStoreTokenCipher
import com.rustyneko.app.data.local.datastore.DataStoreSessionStore
import com.rustyneko.app.data.local.datastore.EncryptedTokenVault
import com.rustyneko.app.data.local.datastore.KeyValueStore
import com.rustyneko.app.data.local.datastore.OAuthFlowStore
import com.rustyneko.app.data.local.datastore.TokenCipher
import com.rustyneko.app.data.local.datastore.TokenVault
import com.rustyneko.app.data.remote.NetworkJson
import com.rustyneko.app.data.remote.OAuthTokenApi
import com.rustyneko.app.data.remote.anilist.AniListApi
import com.rustyneko.app.data.remote.anilist.AniListRemoteDataSource
import com.rustyneko.app.data.remote.kitsu.KitsuApi
import com.rustyneko.app.data.remote.kitsu.KitsuRemoteDataSource
import com.rustyneko.app.data.remote.mal.MalApi
import com.rustyneko.app.data.remote.mal.MalRemoteDataSource
import com.rustyneko.app.data.repository.AnimeRepositoryImpl
import com.rustyneko.app.data.repository.ArtworkRepositoryImpl
import com.rustyneko.app.data.repository.AuthRepositoryImpl
import com.rustyneko.app.data.repository.LibraryRepositoryImpl
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.data.repository.SyncRepositoryImpl
import com.rustyneko.app.domain.artwork.ArtworkResolver
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.repository.ArtworkRepository
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.domain.repository.LibraryRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import com.rustyneko.app.domain.repository.ProviderDataSource
import com.rustyneko.app.domain.repository.SyncRepository
import com.rustyneko.app.domain.sync.SyncPlanner
import com.rustyneko.app.domain.usecase.AddToLibraryUseCase
import com.rustyneko.app.domain.usecase.GetHomeFeedUseCase
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import com.rustyneko.app.domain.usecase.ResolveArtworkUseCase
import com.rustyneko.app.domain.usecase.ResolveSyncConflictUseCase
import com.rustyneko.app.domain.usecase.SearchAnimeUseCase
import com.rustyneko.app.domain.usecase.SyncProviderUseCase
import com.rustyneko.app.domain.usecase.UpdateEpisodeProgressUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RustyNekoDatabase =
        Room.databaseBuilder(context, RustyNekoDatabase::class.java, "rustyneko.db")
            .addMigrations(*DatabaseMigrations.ALL)
            .build()

    @Provides fun provideAnimeDao(db: RustyNekoDatabase): AnimeDao = db.animeDao()
    @Provides fun provideLibraryDao(db: RustyNekoDatabase): LibraryDao = db.libraryDao()
    @Provides fun provideEpisodeProgressDao(db: RustyNekoDatabase): EpisodeProgressDao = db.episodeProgressDao()
    @Provides fun provideFavouriteDao(db: RustyNekoDatabase): FavouriteDao = db.favouriteDao()
    @Provides fun provideUserPreferencesDao(db: RustyNekoDatabase): UserPreferencesDao = db.userPreferencesDao()
    @Provides fun provideConnectedAccountDao(db: RustyNekoDatabase): ConnectedAccountDao = db.connectedAccountDao()
    @Provides fun provideSyncHistoryDao(db: RustyNekoDatabase): SyncHistoryDao = db.syncHistoryDao()
    @Provides fun provideCachedArtworkDao(db: RustyNekoDatabase): CachedArtworkDao = db.cachedArtworkDao()
    @Provides fun provideSyncStateDao(db: RustyNekoDatabase): SyncStateDao = db.syncStateDao()
    @Provides fun provideSyncConflictDao(db: RustyNekoDatabase): SyncConflictDao = db.syncConflictDao()
    @Provides fun provideAiringScheduleDao(db: RustyNekoDatabase): AiringScheduleDao = db.airingScheduleDao()
    @Provides fun provideCollectionDao(db: RustyNekoDatabase): CollectionDao = db.collectionDao()
    @Provides fun provideJournalDao(db: RustyNekoDatabase): JournalDao = db.journalDao()
    @Provides fun provideAchievementDao(db: RustyNekoDatabase): AchievementDao = db.achievementDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.NONE
                },
            )
            .build()

    @Provides
    @Singleton
    internal fun provideAniListApi(client: OkHttpClient): AniListApi =
        Retrofit.Builder()
            .baseUrl(ApiConfig.ANILIST_GRAPHQL_BASE_URL)
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AniListApi::class.java)

    @Provides
    @Singleton
    internal fun provideMalApi(client: OkHttpClient): MalApi =
        Retrofit.Builder()
            .baseUrl(ApiConfig.MAL_API_BASE_URL)
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(MalApi::class.java)

    @Provides
    @Singleton
    internal fun provideKitsuApi(client: OkHttpClient): KitsuApi =
        Retrofit.Builder()
            .baseUrl(ApiConfig.KITSU_BASE_URL)
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/vnd.api+json".toMediaType()))
            .build()
            .create(KitsuApi::class.java)

    @Provides
    @Singleton
    internal fun provideOAuthTokenApi(client: OkHttpClient): OAuthTokenApi =
        Retrofit.Builder()
            .baseUrl("https://anilist.co/")
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OAuthTokenApi::class.java)

    @Provides
    @Singleton
    fun provideBetterPosterApi(client: OkHttpClient): BetterPosterApi =
        Retrofit.Builder()
            .baseUrl(ApiConfig.BETTERPOSTER_BASE_URL)
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BetterPosterApi::class.java)

    @Provides
    @Singleton
    fun provideCinemetaApi(client: OkHttpClient): CinemetaApi =
        Retrofit.Builder()
            .baseUrl(ApiConfig.CINEMETA_BASE_URL)
            .client(client)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CinemetaApi::class.java)

    @Provides
    @Singleton
    fun provideOAuthFlowStore(store: KeyValueStore): OAuthFlowStore = OAuthFlowStore(store)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds @Singleton abstract fun bindKeyValueStore(impl: DataStoreSessionStore): KeyValueStore
    @Binds @Singleton abstract fun bindTokenCipher(impl: AndroidKeyStoreTokenCipher): TokenCipher
    @Binds @Singleton abstract fun bindTokenVault(impl: EncryptedTokenVault): TokenVault

    @Binds @Singleton abstract fun bindAnimeRepository(impl: AnimeRepositoryImpl): AnimeRepository
    @Binds @Singleton abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository
    @Binds @Singleton abstract fun bindArtworkRepository(impl: ArtworkRepositoryImpl): ArtworkRepository
    @Binds @Singleton abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository
    @Binds @Singleton abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository
    @Binds @Singleton abstract fun bindSyncRepository(impl: SyncRepositoryImpl): SyncRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DomainModule {
    @Provides
    @Singleton
    fun provideProviderDataSources(
        anilist: AniListRemoteDataSource,
        mal: MalRemoteDataSource,
        kitsu: KitsuRemoteDataSource,
    ): Map<Provider, @JvmSuppressWildcards ProviderDataSource> = mapOf(
        Provider.ANILIST to anilist,
        Provider.MYANIMELIST to mal,
        Provider.KITSU to kitsu,
    )

    @Provides
    @Singleton
    fun provideRemoteLibraryDataSources(
        anilist: AniListRemoteDataSource,
        mal: MalRemoteDataSource,
        kitsu: KitsuRemoteDataSource,
    ): Map<Provider, @JvmSuppressWildcards RemoteLibraryDataSource> = mapOf(
        Provider.ANILIST to anilist,
        Provider.MYANIMELIST to mal,
        Provider.KITSU to kitsu,
    )
    @Provides @Singleton fun provideArtworkResolver(): ArtworkResolver = ArtworkResolver()
    @Provides @Singleton fun provideSyncPlanner(): SyncPlanner = SyncPlanner()

    @Provides fun provideSearchAnimeUseCase(repo: AnimeRepository) = SearchAnimeUseCase(repo)
    @Provides fun provideGetHomeFeedUseCase(repo: AnimeRepository) = GetHomeFeedUseCase(repo)
    @Provides fun provideObserveLibraryUseCase(repo: LibraryRepository) = ObserveLibraryUseCase(repo)
    @Provides fun provideAddToLibraryUseCase(repo: LibraryRepository) = AddToLibraryUseCase(repo)
    @Provides fun provideUpdateEpisodeProgressUseCase(repo: LibraryRepository) = UpdateEpisodeProgressUseCase(repo)
    @Provides fun provideResolveArtworkUseCase(repo: ArtworkRepository) = ResolveArtworkUseCase(repo)
    @Provides fun provideSyncProviderUseCase(repo: SyncRepository) = SyncProviderUseCase(repo)
    @Provides fun provideResolveSyncConflictUseCase(repo: SyncRepository) = ResolveSyncConflictUseCase(repo)
}
