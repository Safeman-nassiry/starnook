package com.starnook.app.data.remote

import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePlaceDiscoveryServiceTest {

    private val service = LivePlaceDiscoveryService()

    @Test
    fun parseOverpassJson_extractsMultiCategoryAndContactMetadata() {
        val sampleJson = """
            {
              "version": 0.6,
              "elements": [
                {
                  "type": "node",
                  "id": 910203,
                  "lat": 33.5898,
                  "lon": -7.6038,
                  "tags": {
                    "name": "Boulangerie Anfa",
                    "amenity": "cafe",
                    "cuisine": "coffee_shop;bakery;breakfast",
                    "addr:city": "Casablanca",
                    "addr:suburb": "Anfa",
                    "addr:street": "Boulevard d'Anfa",
                    "addr:housenumber": "42",
                    "opening_hours": "Mo-Su 07:00-22:00",
                    "phone": "+212522000111",
                    "website": "https://anfa.example.ma",
                    "wikimedia_commons": "File:Casablanca_Cafe_Example.jpg"
                  }
                },
                {
                  "type": "way",
                  "id": 445566,
                  "center": { "lat": 31.6311, "lon": -7.9892 },
                  "tags": {
                    "name": "Dar Medina",
                    "amenity": "restaurant",
                    "cuisine": "moroccan"
                  }
                },
                {
                  "type": "node",
                  "id": 999999,
                  "lat": 31.6300,
                  "lon": -7.9800,
                  "tags": {
                    "amenity": "cafe"
                  }
                }
              ]
            }
        """.trimIndent()

        val places = service.parseOverpassJson(sampleJson, defaultCity = "Marrakech")
        assertEquals(2, places.size)

        val cafe = places[0]
        assertEquals("osm-node-910203", cafe.id)
        assertEquals("Boulangerie Anfa", cafe.name)
        assertEquals("Casablanca", cafe.city)
        assertEquals("Anfa", cafe.neighborhood)
        assertEquals("42 Boulevard d'Anfa", cafe.address)
        assertEquals("+212522000111", cafe.phone)
        assertEquals("https://anfa.example.ma", cafe.website)
        assertEquals("Mo-Su 07:00-22:00", cafe.openingHours)
        assertEquals(PlaceSource.OPENSTREETMAP, cafe.source)
        assertTrue(PlaceCategory.CAFE in cafe.allCategories())
        assertTrue(PlaceCategory.BAKERY in cafe.allCategories())
        assertTrue(PlaceCategory.BRUNCH in cafe.allCategories())
        assertEquals(
            listOf("https://commons.wikimedia.org/wiki/Special:FilePath/Casablanca_Cafe_Example.jpg?width=900"),
            cafe.photoPaths,
        )

        val wayRestaurant = places[1]
        assertEquals("osm-way-445566", wayRestaurant.id)
        assertEquals("Marrakech", wayRestaurant.city)
        assertEquals(31.6311, wayRestaurant.latitude, 0.0001)
    }

    @Test
    fun parsePhotonGeoJson_filtersOutBusStopsAndExtractsFoodVenues() {
        val samplePhoton = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 12230614691,
                    "osm_key": "highway",
                    "osm_value": "bus_stop",
                    "name": "Cafe Retaurant Aymane",
                    "countrycode": "MA",
                    "city": "Marrakech"
                  },
                  "geometry": { "type": "Point", "coordinates": [-7.9965, 31.6412] }
                },
                {
                  "type": "Feature",
                  "properties": {
                    "osm_type": "N",
                    "osm_id": 1255918356,
                    "osm_key": "amenity",
                    "osm_value": "cafe",
                    "name": "Cafe Baghdadia",
                    "street": "Avenue Abd El Krim El Khattabi",
                    "housenumber": "148",
                    "locality": "Guéliz",
                    "city": "Marrakech مراكش",
                    "countrycode": "MA"
                  },
                  "geometry": { "type": "Point", "coordinates": [-8.0172, 31.6361] }
                }
              ]
            }
        """.trimIndent()

        val places = service.parsePhotonGeoJson(samplePhoton, defaultCity = "Marrakech")
        assertEquals(1, places.size)
        val cafe = places.first()
        assertEquals("osm-node-1255918356", cafe.id)
        assertEquals("Cafe Baghdadia", cafe.name)
        assertEquals("Marrakech", cafe.city)
        assertEquals("Guéliz", cafe.neighborhood)
        assertEquals("148 Avenue Abd El Krim El Khattabi", cafe.address)
        assertEquals(PlaceCategory.CAFE, cafe.category)
    }
}
