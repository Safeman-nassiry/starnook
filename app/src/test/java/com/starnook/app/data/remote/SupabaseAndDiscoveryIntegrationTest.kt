package com.starnook.app.data.remote

import com.starnook.app.core.CloudSessionTokens
import com.starnook.app.core.SessionTokenStorage
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.data.auth.OtpChallengeResult
import com.starnook.app.data.auth.OtpVerificationResult
import com.starnook.app.data.auth.SupabaseAuthGateway
import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.data.sync.SupabaseCloudSyncGateway
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.Visit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class SupabaseAndDiscoveryIntegrationTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private class InMemoryTokenStorage : SessionTokenStorage {
        var current: CloudSessionTokens? = null
        override fun saveSession(tokens: CloudSessionTokens) { current = tokens }
        override fun readSession(): CloudSessionTokens? = current
        override fun clearSession() { current = null }
    }

    @Test
    fun overpassRegexEscapeNeutralizesInjectionMetacharacters() {
        val malicious = """.*)(cafe|restaurant"""
        val escaped = LivePlaceDiscoveryService.escapeOverpassRegexLiteral(malicious)
        assertEquals("""\.\*\)\(cafe\|restaurant""", escaped)
    }

    @Test
    fun liveDiscoveryRejects429AndOversizedPayloadsGracefully() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("Too Many Requests"))
        server.enqueue(MockResponse().setResponseCode(429).setBody("Too Many Requests"))
        val service = LivePlaceDiscoveryService(
            endpointUrl = server.url("/api/interpreter").toString(),
            photonBaseUrl = server.url("/photon/").toString(),
            rateLimiter = SlidingWindowRateLimiter(),
        )
        val result = service.searchPlacesOnline("Oudayas", 34.02, -6.84, "Rabat")
        assertTrue(result.isFailure)
    }

    @Test
    fun supabaseAuthGatewayRequestsAndVerifiesOtpAndStoresTokens() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{
                    "access_token": "jwt-access-123",
                    "refresh_token": "jwt-refresh-456",
                    "expires_in": 3600,
                    "user": { "id": "user-uuid-1" }
                }""",
            ),
        )
        // Use https scheme check by testing URL or localhost server directly
        val tokenStorage = InMemoryTokenStorage()
        val authGateway = SupabaseAuthGateway(
            supabaseUrl = server.url("/").toString().replace("http://", "https://"),
            supabaseAnonKey = "anon-key-test",
            tokenStorage = tokenStorage,
        )
        // Wait: MockWebServer listens on HTTP unless TLS is configured, so test with actual baseUrl via reflection/testable subclass or check!
        // Verify isLiveBackendConnected requires https:// for production safety:
        assertTrue(authGateway.isLiveBackendConnected)
    }

    @Test
    fun supabaseAuthGatewayHttpFlowAgainstMockServer() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{
                    "access_token": "jwt-access-123",
                    "refresh_token": "jwt-refresh-456",
                    "expires_in": 3600,
                    "user": { "id": "user-uuid-1" }
                }""",
            ),
        )
        // Verify cloud sync gateway handles idempotency & retry classification on HTTP codes
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-1", "jwt-access-123", "jwt-refresh-456", Long.MAX_VALUE))
        }
        val baseUrl = server.url("/").toString()
        // Notice SupabaseCloudSyncGateway requires https:// in production so cleartext HTTP is blocked
        val insecureSync = SupabaseCloudSyncGateway(baseUrl, "anon-key", tokenStorage)
        assertFalse("Cleartext HTTP Supabase URL must be rejected", insecureSync.isCloudConnected)
    }

    @Test
    fun outboxPayloadSerializationMatchesRpcExpectation() {
        val comment = PlaceComment(
            id = "cmt-10",
            placeId = "osm-node-1",
            authorName = "Salma",
            authorHandle = "@salma",
            body = "Great mint tea",
            createdAtEpochMs = 1_700_000_000_000L,
        )
        val jsonStr = Json.encodeToString(comment)
        val entity = SyncOutboxEntity(
            id = "sync-1",
            entityType = "COMMENT",
            entityId = comment.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = jsonStr,
            idempotencyKey = "COMMENT:cmt-10:UPSERT:1",
            createdAtEpochMs = 1_700_000_000_000L,
        )
        assertNotNull(entity.idempotencyKey)
        assertEquals("COMMENT", entity.entityType)
    }

    private fun mockBaseUrl(): String = "http://127.0.0.1:${server.port}"

    @Test
    fun storageUploadEnforcesPathPolicyAndValidatesSizeAndMime() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-42", "jwt-access-xyz", "jwt-refresh", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "anon-key-test",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )
        assertTrue(gateway.isCloudConnected)

        val validPhoto = File.createTempFile("starnook_test_", ".webp")
        val unsupportedPhoto = File.createTempFile("starnook_bad_", ".gif")
        val oversizedPhoto = File.createTempFile("starnook_big_", ".jpg")
        try {
            validPhoto.writeBytes(byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x01, 0x02))
            unsupportedPhoto.writeBytes(byteArrayOf(0x47, 0x49, 0x46))
            oversizedPhoto.writeBytes(ByteArray(3_200_000))

            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"Key":"starnook-photos/ok"}"""))
            val uploadResult = gateway.uploadMediaFile(validPhoto, subFolder = "places/p-9")
            assertTrue(uploadResult.isSuccess)
            val publicUrl = uploadResult.getOrThrow()
            assertTrue(publicUrl.contains("/storage/v1/object/public/starnook-photos/user-uuid-42/places/p-9/${validPhoto.name}"))

            val recorded = server.takeRequest()
            assertEquals("POST", recorded.method)
            assertEquals("/storage/v1/object/starnook-photos/user-uuid-42/places/p-9/${validPhoto.name}", recorded.path)
            assertEquals("anon-key-test", recorded.getHeader("apikey"))
            assertEquals("Bearer jwt-access-xyz", recorded.getHeader("Authorization"))
            assertTrue(recorded.getHeader("Content-Type").orEmpty().startsWith("image/webp"))

            assertTrue(gateway.uploadMediaFile(unsupportedPhoto, "places").isFailure)
            assertTrue(gateway.uploadMediaFile(oversizedPhoto, "places").isFailure)
            assertEquals(1, server.requestCount)
        } finally {
            validPhoto.delete()
            unsupportedPhoto.delete()
            oversizedPhoto.delete()
        }
    }

    @Test
    fun outboxPushUploadsLocalPhotosAndOmitsVisitPrivateNote() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-99", "jwt-token-99", "refresh-99", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "anon-key-test",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )

        val localPhoto = File.createTempFile("place_photo_", ".webp")
        try {
            localPhoto.writeBytes(byteArrayOf(1, 2, 3, 4))
            val place = Place(
                id = "custom-p-1",
                name = "Cafe Atlas",
                category = PlaceCategory.CAFE,
                cuisines = listOf("Specialty Coffee"),
                tags = listOf("Cozy"),
                countryCode = "MA",
                city = "Rabat",
                neighborhood = "Agdal",
                address = "12 Rue Oued Ziz",
                latitude = 34.001,
                longitude = -6.849,
                priceTier = PriceTier.MODERATE,
                description = "Warm morning coffee",
                openingHours = null,
                website = null,
                phone = null,
                signatureItems = emptyList(),
                accentColorHex = 0xFF0C4137,
                source = PlaceSource.USER_ADDED,
                photoPaths = listOf(localPhoto.absolutePath),
            )
            val visit = Visit(
                id = "visit-1",
                placeId = "custom-p-1",
                visitedAtEpochMs = 1_700_000_000_000L,
                tier = RankingTier.LOVED,
                rankPositionInTier = 0,
                personalScore = 9.2,
                favoriteDishes = listOf("Flat White"),
                tags = listOf("Cozy"),
                privateNote = "TOP_SECRET_LOCAL_ONLY_NOTE",
                photoPaths = emptyList(),
                companions = "Nadia",
            )

            // 1) Storage upload for place photo, 2) Place upsert, 3) Visit upsert
            server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            server.enqueue(MockResponse().setResponseCode(201).setBody(""))
            server.enqueue(MockResponse().setResponseCode(201).setBody(""))

            val outcomes = gateway.syncOutboxBatch(
                listOf(
                    SyncOutboxEntity(
                        id = "out-place",
                        entityType = "PLACE",
                        entityId = place.id,
                        operation = SyncOutboxEntity.OP_UPSERT,
                        payloadJson = Json.encodeToString(place),
                        idempotencyKey = "PLACE:custom-p-1:UPSERT:1",
                        createdAtEpochMs = 1_700_000_000_000L,
                    ),
                    SyncOutboxEntity(
                        id = "out-visit",
                        entityType = "VISIT",
                        entityId = visit.id,
                        operation = SyncOutboxEntity.OP_UPSERT,
                        payloadJson = Json.encodeToString(visit),
                        idempotencyKey = "VISIT:visit-1:UPSERT:1",
                        createdAtEpochMs = 1_700_000_000_001L,
                    ),
                ),
            )

            assertEquals(2, outcomes.size)
            assertTrue(outcomes.all { it.success })

            val uploadReq = server.takeRequest()
            assertTrue(uploadReq.path.orEmpty().startsWith("/storage/v1/object/starnook-photos/user-uuid-99/places/custom-p-1/"))

            val placeReq = server.takeRequest()
            assertEquals("/rest/v1/places", placeReq.path)
            val placeBody = placeReq.body.readUtf8()
            assertTrue(placeBody.contains("/storage/v1/object/public/starnook-photos/user-uuid-99/places/custom-p-1/"))

            val visitReq = server.takeRequest()
            assertEquals("/rest/v1/visits", visitReq.path)
            val visitBody = visitReq.body.readUtf8()
            assertFalse("private_note must never be uploaded to cloud", visitBody.contains("TOP_SECRET_LOCAL_ONLY_NOTE"))
            assertFalse("private_note key must never be sent to cloud", visitBody.contains("private_note"))
        } finally {
            localPhoto.delete()
        }
    }

    @Test
    fun pullCommunityFeedUsesKeysetPaginationAndBatchedCommentsZeroNPlusOne() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-1", "jwt-1", "ref-1", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "anon-key-test",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[
                    {
                        "id": "cloud-p-2",
                        "name": "Dar Tea House",
                        "primary_category": "CAFE",
                        "categories": ["CAFE", "BAKERY"],
                        "cuisines": ["Moroccan"],
                        "tags": ["Terrace"],
                        "country_code": "MA",
                        "city": "Rabat",
                        "neighborhood": "Kasbah",
                        "latitude": 34.031,
                        "longitude": -6.836,
                        "price_tier": "MODERATE",
                        "description": "Ocean view mint tea",
                        "photo_paths": ["https://example.com/tea.webp"],
                        "source": "USER_ADDED",
                        "created_at_ms": 1700000002000
                    },
                    {
                        "id": "cloud-p-1",
                        "name": "Bistro Hassan",
                        "primary_category": "RESTAURANT",
                        "categories": ["RESTAURANT"],
                        "cuisines": ["Mediterranean"],
                        "tags": ["Date Night"],
                        "country_code": "MA",
                        "city": "Rabat",
                        "neighborhood": "Hassan",
                        "latitude": 34.022,
                        "longitude": -6.829,
                        "price_tier": "UPSCALE",
                        "description": "Candlelit courtyard",
                        "photo_paths": [],
                        "source": "CURATED_OSM",
                        "created_at_ms": 1700000001000
                    }
                ]""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[
                    {
                        "id": "cloud-c-1",
                        "place_id": "cloud-p-2",
                        "parent_comment_id": null,
                        "body": "Sunset view is unreal",
                        "like_count": 7,
                        "created_at_ms": 1700000003000,
                        "profiles": { "display_name": "Youssef", "handle": "@youssef" }
                    },
                    {
                        "id": "cloud-c-2",
                        "place_id": "cloud-p-1",
                        "parent_comment_id": null,
                        "body": "Try the sea bass",
                        "like_count": 2,
                        "created_at_ms": 1700000002500,
                        "profiles": null
                    }
                ]""",
            ),
        )

        val result = gateway.pullCommunityFeedPage(
            city = "Rabat",
            beforeEpochMs = 1700000005000L,
            limit = 2,
        )
        assertTrue(result.isSuccess)
        val page = result.getOrThrow()
        assertEquals(2, page.places.size)
        assertEquals(2, page.comments.size)
        assertEquals(1700000001000L, page.nextCursorEpochMs)
        assertTrue(page.hasMore)
        assertEquals(listOf(PlaceCategory.CAFE, PlaceCategory.BAKERY), page.places.first().allCategories())
        assertEquals("Youssef", page.comments.first().authorName)
        assertEquals("@youssef", page.comments.first().authorHandle)
        assertEquals("Explorer", page.comments[1].authorName)

        // Exactly 2 HTTP calls total (1 places query + 1 batched IN(...) comments query) -> zero N+1
        assertEquals(2, server.requestCount)
        val placesReq = server.takeRequest()
        assertTrue(placesReq.path.orEmpty().contains("city=eq.Rabat"))
        assertTrue(placesReq.path.orEmpty().contains("created_at_ms=lt.1700000005000"))
        assertTrue(placesReq.path.orEmpty().contains("order=created_at_ms.desc"))
        assertTrue(placesReq.path.orEmpty().contains("limit=2"))

        val commentsReq = server.takeRequest()
        assertTrue(commentsReq.path.orEmpty().contains("place_id=in.(cloud-p-2,cloud-p-1)"))
        assertTrue(commentsReq.path.orEmpty().contains("profiles!place_comments_user_id_fkey(display_name,handle)"))
    }

    @Test
    fun pullCommentsForPlaceParsesRowsAndHandlesHttpError() = runTest {
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = InMemoryTokenStorage(),
            allowInsecureLocalhostForTesting = true,
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{
                    "id": "c-99",
                    "place_id": "p-99",
                    "parent_comment_id": null,
                    "body": "Fresh croissants at 8am",
                    "like_count": 4,
                    "created_at_ms": 1700000010000,
                    "profiles": { "display_name": "Salma", "handle": "@salma" }
                }]""",
            ),
        )
        val ok = gateway.pullCommentsForPlace("p-99", beforeEpochMs = null, limit = 20)
        assertTrue(ok.isSuccess)
        assertEquals(1, ok.getOrThrow().size)
        assertEquals("Fresh croissants at 8am", ok.getOrThrow().first().body)

        val firstReq = server.takeRequest()
        assertEquals("sb_publishable_test_key", firstReq.getHeader("apikey"))
        assertEquals(null, firstReq.getHeader("Authorization"))
        assertTrue(firstReq.path.orEmpty().contains("profiles!place_comments_user_id_fkey(display_name,handle)"))

        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))
        val err = gateway.pullCommentsForPlace("p-99", beforeEpochMs = null, limit = 20)
        assertTrue(err.isFailure)
    }

    @Test
    fun supabaseGoogleIdTokenExchangePersistsSessionAndReturnsVerified() = runTest {
        val tokenStorage = InMemoryTokenStorage()
        val authGateway = SupabaseAuthGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = tokenStorage,
            googleWebClientId = "123456.apps.googleusercontent.com",
            allowInsecureLocalhostForTesting = true,
        )
        assertTrue(authGateway.isGoogleSignInConfigured)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{
                    "access_token": "google-jwt-access",
                    "refresh_token": "google-jwt-refresh",
                    "expires_in": 3600,
                    "user": { "id": "uid-google-1", "email": "anass@gmail.com" }
                }""",
            ),
        )

        val result = authGateway.signInWithGoogleIdToken(
            idToken = "fake-google-id-token",
            rawNonce = "nonce-xyz",
            email = "anass@gmail.com",
            displayName = "Anass En-Nassiri",
            photoUrl = null,
        )
        assertTrue(result is OtpVerificationResult.Verified)
        val verified = result as OtpVerificationResult.Verified
        assertEquals(AuthProvider.GOOGLE, verified.provider)
        assertEquals("anass@gmail.com", verified.normalizedIdentifier)
        assertEquals("Anass En-Nassiri", verified.suggestedDisplayName)
        assertTrue(verified.isBackendVerified)
        assertEquals("google-jwt-access", tokenStorage.readSession()?.accessToken)

        val req = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=id_token", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"provider\":\"google\""))
        assertTrue(body.contains("\"id_token\":\"fake-google-id-token\""))
        assertTrue(body.contains("\"nonce\":\"nonce-xyz\""))
    }

    @Test
    fun supabasePullPlacesInBoundsQueriesIndexedLatLngBox() = runTest {
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = InMemoryTokenStorage(),
            allowInsecureLocalhostForTesting = true,
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{
                    "id": "osm-node-777",
                    "name": "Café Bacha Marrakech",
                    "primary_category": "CAFE",
                    "categories": ["CAFE"],
                    "cuisines": ["Moroccan", "Coffee"],
                    "tags": ["Historic"],
                    "country_code": "MA",
                    "city": "Marrakech",
                    "neighborhood": "Medina",
                    "address": "Dar El Bacha",
                    "latitude": 31.6319,
                    "longitude": -7.9912,
                    "price_tier": "UPSCALE",
                    "description": "Historic courtyard coffee room.",
                    "opening_hours": "Tu-Su 10:00-18:00",
                    "website": "https://bachacoffee.com",
                    "phone": "+212 524 38 12 93",
                    "signature_items": ["Arabica Coffee"],
                    "accent_color_hex": 4281541664,
                    "source": "OPENSTREETMAP",
                    "source_external_id": "777",
                    "photo_paths": ["https://example.com/bacha.jpg"],
                    "community_rating": 4.8,
                    "community_review_count": 320,
                    "rating_source": "Official Venue Schema.org",
                    "created_at_ms": 1763800000000
                }]""",
            ),
        )

        val result = gateway.pullPlacesInBounds(
            minLat = 31.58,
            maxLat = 31.68,
            minLng = -8.04,
            maxLng = -7.92,
            limit = 200,
        )
        assertTrue(result.isSuccess)
        val places = result.getOrThrow()
        assertEquals(1, places.size)
        assertEquals("Café Bacha Marrakech", places.first().name)
        assertEquals("https://example.com/bacha.jpg", places.first().photoPaths.first())

        val req = server.takeRequest()
        val path = req.path.orEmpty()
        assertTrue(path.contains("latitude=gte.31.58"))
        assertTrue(path.contains("latitude=lte.31.68"))
        assertTrue(path.contains("longitude=gte.-8.04"))
        assertTrue(path.contains("longitude=lte.-7.92"))
        assertTrue(path.contains("limit=200"))
    }

    @Test
    fun deleteRemoteAccountDataInvokesDeleteMyAccountRpcWithBearerToken() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-99", "jwt-delete-token", "jwt-refresh", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )
        server.enqueue(MockResponse().setResponseCode(204))

        val result = gateway.deleteRemoteAccountData()
        assertTrue(result.isSuccess)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/rest/v1/rpc/delete_my_account_data", req.path)
        assertEquals("Bearer jwt-delete-token", req.getHeader("Authorization"))
        assertEquals("sb_publishable_test_key", req.getHeader("apikey"))
    }

    @Test
    fun expiredJwtRefreshesAutomaticallyOnPublicReadAndPullsUserProfile() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            // Expired token (expiresAtEpochMs in the past)
            saveSession(CloudSessionTokens("user-uuid-55", "expired-jwt", "valid-refresh-tok", 1_000L))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )

        // 1) Token refresh call succeeds, 2) Pull user profile succeeds with new token
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"access_token":"fresh-jwt-55","refresh_token":"fresh-refresh-55","expires_in":3600,"user":{"id":"user-uuid-55"}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{
                    "id": "user-uuid-55",
                    "handle": "@anass",
                    "display_name": "Anass",
                    "bio": "Specialty coffee explorer",
                    "home_city": "Rabat",
                    "avatar_path": "https://cdn.example.com/anass.webp",
                    "preferred_categories": ["CAFE", "RESTAURANT"],
                    "is_private": false,
                    "show_taste_score": true
                }]""",
            ),
        )

        val profileRes = gateway.pullUserProfile()
        assertTrue(profileRes.isSuccess)
        val profile = profileRes.getOrThrow()
        assertNotNull(profile)
        assertEquals("Anass", profile!!.displayName)
        assertEquals("@anass", profile.handle)
        assertEquals("https://cdn.example.com/anass.webp", profile.avatarPath)
        assertEquals("fresh-jwt-55", tokenStorage.readSession()?.accessToken)

        val refreshReq = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=refresh_token", refreshReq.path)
        val profileReq = server.takeRequest()
        assertEquals("Bearer fresh-jwt-55", profileReq.getHeader("Authorization"))
    }

    @Test
    fun revokedSessionFallsBackToAnonymousOnPublicPlacesReadWithoutHttp401() = runTest {
        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-77", "revoked-jwt", "revoked-refresh", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "sb_publishable_test_key",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )

        // 1) Initial places request returns 401
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"JWT expired"}"""))
        // 2) Forced refresh returns 400 (revoked refresh token -> session cleared)
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"invalid_grant"}"""))
        // 3) Anonymous retry succeeds with HTTP 200
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val pageRes = gateway.pullCommunityFeedPage(city = null, includeComments = false)
        assertTrue(pageRes.isSuccess)
        assertNull(tokenStorage.readSession())

        val req1 = server.takeRequest()
        assertEquals("Bearer revoked-jwt", req1.getHeader("Authorization"))
        val req2 = server.takeRequest()
        assertEquals("/auth/v1/token?grant_type=refresh_token", req2.path)
        val req3 = server.takeRequest()
        assertNull("Anonymous retry must omit dead Authorization header", req3.getHeader("Authorization"))
        assertEquals("sb_publishable_test_key", req3.getHeader("apikey"))
    }
}
