package com.booknest.android.di

import android.content.Context
import androidx.room.Room
import com.booknest.android.data.local.AnnotationDao
import com.booknest.android.data.local.BookDao
import com.booknest.android.data.local.BookNestDatabase
import com.booknest.android.data.local.LibraryDao
import com.booknest.android.data.local.LocalUserDao
import com.booknest.android.data.local.OfflineDownloadDao
import com.booknest.android.data.local.SessionAndInterestDao
import com.booknest.android.data.remote.FreeDictionaryApi
import com.booknest.android.data.remote.IiifArchiveApi
import com.booknest.android.data.remote.InternetArchiveApi
import com.booknest.android.data.remote.OpenLibraryApi
import com.booknest.android.data.remote.WiktionaryApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        prettyPrint = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val httpCacheDir = File(context.cacheDir, "http_cache")
        val cache = Cache(httpCacheDir, 50L * 1024L * 1024L) // 50 MB HTTP response cache
        return OkHttpClient.Builder()
            .cache(cache)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "BookNest-Android/1.1 (https://openlibrary.org)")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideOpenLibraryApi(client: OkHttpClient, json: Json): OpenLibraryApi =
        buildRetrofit(OpenLibraryApi.BASE_URL, client, json).create(OpenLibraryApi::class.java)

    @Provides
    @Singleton
    fun provideInternetArchiveApi(client: OkHttpClient, json: Json): InternetArchiveApi =
        buildRetrofit(InternetArchiveApi.BASE_URL, client, json).create(InternetArchiveApi::class.java)

    @Provides
    @Singleton
    fun provideIiifArchiveApi(client: OkHttpClient, json: Json): IiifArchiveApi =
        buildRetrofit(IiifArchiveApi.BASE_URL, client, json).create(IiifArchiveApi::class.java)

    @Provides
    @Singleton
    fun provideFreeDictionaryApi(client: OkHttpClient, json: Json): FreeDictionaryApi =
        buildRetrofit(FreeDictionaryApi.BASE_URL, client, json).create(FreeDictionaryApi::class.java)

    @Provides
    @Singleton
    fun provideWiktionaryApi(client: OkHttpClient, json: Json): WiktionaryApi =
        buildRetrofit(WiktionaryApi.BASE_URL, client, json).create(WiktionaryApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BookNestDatabase =
        Room.databaseBuilder(context, BookNestDatabase::class.java, "booknest.db")
            .addMigrations(BookNestDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides
    fun provideBookDao(db: BookNestDatabase): BookDao = db.bookDao()

    @Provides
    fun provideLibraryDao(db: BookNestDatabase): LibraryDao = db.libraryDao()

    @Provides
    fun provideAnnotationDao(db: BookNestDatabase): AnnotationDao = db.annotationDao()

    @Provides
    fun provideSessionDao(db: BookNestDatabase): SessionAndInterestDao = db.sessionAndInterestDao()

    @Provides
    fun provideLocalUserDao(db: BookNestDatabase): LocalUserDao = db.localUserDao()

    @Provides
    fun provideOfflineDownloadDao(db: BookNestDatabase): OfflineDownloadDao = db.offlineDownloadDao()
}
