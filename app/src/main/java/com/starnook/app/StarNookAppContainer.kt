package com.starnook.app

import android.content.Context
import com.starnook.app.core.AndroidKeystoreTokenStorage
import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.GrowthAnalyticsTracker
import com.starnook.app.core.SessionTokenStorage
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.data.auth.AuthGateway
import com.starnook.app.data.auth.SandboxAuthVerificationManager
import com.starnook.app.data.auth.SupabaseAuthGateway
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.remote.GlobalCatalogShardService
import com.starnook.app.data.remote.LivePlaceDiscoveryService
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.data.sync.CloudSyncGateway
import com.starnook.app.data.sync.LocalOnlySyncGateway
import com.starnook.app.data.sync.SupabaseCloudSyncGateway
import com.starnook.app.notifications.StarNookNotificationManager
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class StarNookAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val rateLimiter: SlidingWindowRateLimiter by lazy { SlidingWindowRateLimiter() }
    val quotaGuard: CostAndQuotaGuard by lazy { CostAndQuotaGuard() }
    val errorTracker: ErrorTracker by lazy { ErrorTracker(appContext) }
    val growthTracker: GrowthAnalyticsTracker by lazy { GrowthAnalyticsTracker(appContext) }
    val sessionTokenStorage: SessionTokenStorage by lazy { AndroidKeystoreTokenStorage(appContext) }

    val sharedHttpClient: OkHttpClient by lazy {
        val httpCacheDir = File(appContext.cacheDir, "http_cache")
        OkHttpClient.Builder()
            .cache(Cache(httpCacheDir, 15L * 1024L * 1024L))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Dedicated high-concurrency OkHttp client for venue photos so image loading never
     * competes with API/map calls and Wikimedia Commons never throttles parallel thumbnails.
     */
    val imageHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        }
        val imageHttpCacheDir = File(appContext.cacheDir, "image_http_cache")
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .cache(Cache(imageHttpCacheDir, 40L * 1024L * 1024L))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(14, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "StarNook/${BuildConfig.VERSION_NAME} (https://github.com/Safeman-nassiry/starnook; Android)")
                    .header("Accept", "image/webp,image/jpeg,image/png,image/*;q=0.8")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val database: StarNookDatabase by lazy {
        StarNookDatabase.build(appContext) {
            // Query callback notifies telemetry of query execution; lightweight counter increment
            quotaGuard.recordSqlQueryDuration(1L)
        }
    }

    val preferencesStore: PreferencesStore by lazy { PreferencesStore(appContext) }

    val imageStorageManager: ImageStorageManager by lazy {
        ImageStorageManager(
            context = appContext,
            rateLimiter = rateLimiter,
            quotaGuard = quotaGuard,
            errorTracker = errorTracker,
        )
    }

    val notificationManager: StarNookNotificationManager by lazy { StarNookNotificationManager(appContext) }

    val appUpdateManager: com.starnook.app.data.update.AppUpdateManager by lazy {
        com.starnook.app.data.update.AppUpdateManager()
    }

    val liveDiscoveryService: LivePlaceDiscoveryService by lazy {
        LivePlaceDiscoveryService(
            httpClient = sharedHttpClient,
            rateLimiter = rateLimiter,
            quotaGuard = quotaGuard,
            errorTracker = errorTracker,
        )
    }

    val placeEnrichmentService: com.starnook.app.data.remote.PlaceEnrichmentService by lazy {
        com.starnook.app.data.remote.PlaceEnrichmentService(
            httpClient = sharedHttpClient,
            foursquareApiKey = BuildConfig.FOURSQUARE_API_KEY,
            errorTracker = errorTracker,
        )
    }

    val globalCatalogShardService: GlobalCatalogShardService by lazy {
        GlobalCatalogShardService(
            cdnBaseUrl = BuildConfig.CATALOG_CDN_URL,
            httpClient = sharedHttpClient,
            errorTracker = errorTracker,
        )
    }

    private val isSupabaseConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    val cloudSyncGateway: CloudSyncGateway by lazy {
        if (isSupabaseConfigured) {
            SupabaseCloudSyncGateway(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
                tokenStorage = sessionTokenStorage,
                httpClient = sharedHttpClient,
                quotaGuard = quotaGuard,
                errorTracker = errorTracker,
            )
        } else {
            LocalOnlySyncGateway()
        }
    }

    val authGateway: AuthGateway by lazy {
        if (isSupabaseConfigured) {
            SupabaseAuthGateway(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
                tokenStorage = sessionTokenStorage,
                googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
                httpClient = sharedHttpClient,
                rateLimiter = rateLimiter,
                quotaGuard = quotaGuard,
                errorTracker = errorTracker,
            )
        } else {
            SandboxAuthVerificationManager(
                allowSandbox = BuildConfig.ALLOW_SANDBOX_AUTH,
                rateLimiter = rateLimiter,
            )
        }
    }

    val repository: StarNookRepository by lazy {
        StarNookRepository(
            context = appContext,
            database = database,
            preferencesStore = preferencesStore,
            imageStorage = imageStorageManager,
            liveDiscoveryService = liveDiscoveryService,
            placeEnrichmentService = placeEnrichmentService,
            globalCatalogShardService = globalCatalogShardService,
            rateLimiter = rateLimiter,
            errorTracker = errorTracker,
        )
    }
}
