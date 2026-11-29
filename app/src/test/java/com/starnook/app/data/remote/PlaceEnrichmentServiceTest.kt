package com.starnook.app.data.remote

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class PlaceEnrichmentServiceTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun samplePlace(website: String? = null) = Place(
        id = "osm-node-12345",
        name = "Café de Flore",
        category = PlaceCategory.CAFE,
        categories = listOf(PlaceCategory.CAFE),
        cuisines = listOf("Coffee", "French"),
        tags = listOf("Live OSM", "Paris"),
        countryCode = "FR",
        city = "Paris",
        neighborhood = "Saint-Germain",
        address = "172 Boulevard Saint-Germain",
        latitude = 48.8540,
        longitude = 2.3325,
        priceTier = PriceTier.MODERATE,
        description = "Historic café in Paris.",
        openingHours = null,
        website = website,
        phone = null,
        signatureItems = emptyList(),
        accentColorHex = 0xFF0C4137L,
        source = PlaceSource.OPENSTREETMAP,
        sourceExternalId = "node/12345",
        createdAtEpochMs = 1_700_000_000_000L,
        photoPaths = emptyList(),
    )

    @Test
    fun extractsOpenGraphImageAndSchemaOrgAggregateRatingFromVenueWebsite() = runTest {
        val baseUrl = "http://127.0.0.1:${server.port}/"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody(
                    """
                    <html>
                      <head>
                        <meta property="og:image" content="https://cdn.example.com/flore-hero.jpg" />
                        <meta property="og:description" content="Iconic Parisian literary café serving espresso and pastries." />
                        <script type="application/ld+json">
                          {
                            "@context": "https://schema.org",
                            "@type": "CafeOrCoffeeShop",
                            "name": "Café de Flore",
                            "image": "https://cdn.example.com/flore-interior.jpg",
                            "telephone": "+33 1 45 48 55 26",
                            "priceRange": "$$$",
                            "openingHours": "Mo-Su 07:30-01:30",
                            "aggregateRating": {
                              "@type": "AggregateRating",
                              "ratingValue": "4.6",
                              "reviewCount": "1240"
                            }
                          }
                        </script>
                      </head>
                      <body>Welcome</body>
                    </html>
                    """.trimIndent(),
                ),
        )

        val service = PlaceEnrichmentService(allowLoopbackForTesting = true)
        val patch = service.enrichPlace(samplePlace(website = baseUrl))

        assertTrue(patch.photoUrls.contains("https://cdn.example.com/flore-interior.jpg"))
        assertTrue(patch.photoUrls.contains("https://cdn.example.com/flore-hero.jpg"))
        assertEquals(4.6, patch.communityRating!!, 0.01)
        assertEquals(1240, patch.communityReviewCount)
        assertEquals("Venue Website", patch.ratingSource)
        assertEquals("+33 1 45 48 55 26", patch.phone)
        assertEquals("Mo-Su 07:30-01:30", patch.openingHours)
        assertEquals(PriceTier.UPSCALE, patch.priceTier)
    }

    @Test
    fun ssrfGuardBlocksPrivateAndLoopbackWebsiteUrlsInProduction() {
        val productionService = PlaceEnrichmentService(allowLoopbackForTesting = false)
        assertNull(productionService.fetchVenueWebsiteMetadata("http://127.0.0.1:${server.port}/secret"))
        assertNull(productionService.fetchVenueWebsiteMetadata("https://127.0.0.1/admin"))
        assertNull(productionService.fetchVenueWebsiteMetadata("https://192.168.1.1/router"))
        assertNull(productionService.fetchVenueWebsiteMetadata("https://169.254.169.254/latest/meta-data/"))
    }

    @Test
    fun enrichesFromWikimediaGeoSearchAndPanoramaxFallbacks() = runTest {
        val base = "http://127.0.0.1:${server.port}"
        // Enqueue Wikimedia Commons GeoSearch response matching "Flore"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "query": {
                        "geosearch": [
                          { "title": "File:Cafe de Flore terrace Paris.jpg" }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val service = PlaceEnrichmentService(
            wikimediaApiBase = "$base/wikimedia",
            panoramaxSearchBase = "$base/panoramax",
            allowLoopbackForTesting = true,
        )
        val patch = service.enrichPlace(samplePlace(website = null))
        assertEquals(1, patch.photoUrls.size)
        assertTrue(patch.photoUrls.first().contains("Special:FilePath/Cafe_de_Flore_terrace_Paris.jpg"))
    }

    @Test
    fun globalPhotonParserAcceptsVenuesOutsideMorocco() {
        val discovery = LivePlaceDiscoveryService()
        val geoJson = """
            {
              "features": [
                {
                  "geometry": { "coordinates": [2.3325, 48.8540] },
                  "properties": {
                    "name": "Café de Flore",
                    "countrycode": "FR",
                    "osm_type": "N",
                    "osm_id": 987654,
                    "osm_key": "amenity",
                    "osm_value": "cafe",
                    "city": "Paris",
                    "locality": "Saint-Germain"
                  }
                }
              ]
            }
        """.trimIndent()
        val places = discovery.parsePhotonGeoJson(geoJson, "Paris")
        assertEquals(1, places.size)
        assertEquals("FR", places.first().countryCode)
        assertEquals("Paris", places.first().city)
    }
}
