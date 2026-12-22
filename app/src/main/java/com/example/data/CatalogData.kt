package com.example.data

import android.net.Uri

object CatalogData {
    val curatedDestinations: List<RecommendedPlace> = listOf(
        RecommendedPlace(
            id = "goa_palolem",
            name = "Palolem & Fort Aguada",
            city = "Goa",
            state = "Goa",
            category = PlaceCategory.NATURE,
            rating = 4.8,
            description = "Golden crescent coves, cliffside Portuguese forts, coastal shacks, and sunset kayaking.",
            bestSeason = "Nov – Feb",
            estimatedCostInr = 22000.0,
            latitude = 15.2993,
            longitude = 74.1240,
            coverTheme = CoverTheme.COAST,
            sampleHighlights = listOf("Fort Aguada Sunset", "Fontainhas Heritage Walk", "Palolem Beach Kayak", "Baga Seafood Shack")
        ),
        RecommendedPlace(
            id = "jaipur_royal",
            name = "Amber Fort & Hawa Mahal",
            city = "Jaipur",
            state = "Rajasthan",
            category = PlaceCategory.HERITAGE,
            rating = 4.9,
            description = "Pink sandstone palaces, hilltop forts, vibrant bazaars, and rooftop Rajasthani dining.",
            bestSeason = "Oct – Mar",
            estimatedCostInr = 18500.0,
            latitude = 26.9124,
            longitude = 75.7873,
            coverTheme = CoverTheme.HERITAGE,
            sampleHighlights = listOf("Amber Fort Morning", "Hawa Mahal Courtyard", "City Palace Museum", "Johari Bazaar Stroll")
        ),
        RecommendedPlace(
            id = "manali_solang",
            name = "Solang Valley & Old Manali",
            city = "Manali",
            state = "Himachal Pradesh",
            category = PlaceCategory.ACTIVITY,
            rating = 4.7,
            description = "Snow-dusted Himalayan peaks, pine-lined river cafes, mountain passes, and paragliding.",
            bestSeason = "Mar – Jun, Dec",
            estimatedCostInr = 24000.0,
            latitude = 32.2432,
            longitude = 77.1892,
            coverTheme = CoverTheme.MOUNTAIN,
            sampleHighlights = listOf("Hadimba Temple", "Solang Valley Cable Car", "Atal Tunnel Drive", "Old Manali Cafes")
        ),
        RecommendedPlace(
            id = "udaipur_lakes",
            name = "Lake Pichola & City Palace",
            city = "Udaipur",
            state = "Rajasthan",
            category = PlaceCategory.HERITAGE,
            rating = 4.9,
            description = "Serene lakefront havelis, sunset boat rides, marble courtyards, and hilltop monsoon views.",
            bestSeason = "Sep – Mar",
            estimatedCostInr = 21000.0,
            latitude = 24.5854,
            longitude = 73.7125,
            coverTheme = CoverTheme.HERITAGE,
            sampleHighlights = listOf("Lake Pichola Boat Ride", "City Palace Complex", "Fateh Sagar Sunset", "Bagore Ki Haveli")
        ),
        RecommendedPlace(
            id = "munnar_tea",
            name = "Munnar Tea Estates",
            city = "Munnar",
            state = "Kerala",
            category = PlaceCategory.NATURE,
            rating = 4.8,
            description = "Rolling emerald tea hills, misty viewpoints, spice gardens, and peaceful hillside homestays.",
            bestSeason = "Sep – Mar",
            estimatedCostInr = 16500.0,
            latitude = 10.0889,
            longitude = 77.0595,
            coverTheme = CoverTheme.MOUNTAIN,
            sampleHighlights = listOf("Eravikulam National Park", "Kolukkumalai Sunrise", "Mattupetty Dam", "Tea Museum Tasting")
        ),
        RecommendedPlace(
            id = "pondy_white_town",
            name = "White Town & Promenade",
            city = "Puducherry",
            state = "Puducherry",
            category = PlaceCategory.ATTRACTION,
            rating = 4.6,
            description = "Pastel French-colonial boulevards, artisanal bakeries, calm rock beach sunrises, and cycling.",
            bestSeason = "Oct – Feb",
            estimatedCostInr = 14000.0,
            latitude = 11.9416,
            longitude = 79.8083,
            coverTheme = CoverTheme.COAST,
            sampleHighlights = listOf("Rock Beach Sunrise", "White Town Cycle Tour", "Auroville Matrimandir", "Artisan Bakery Brunch")
        ),
        RecommendedPlace(
            id = "rishikesh_ganga",
            name = "Triveni Ghat & Rafting",
            city = "Rishikesh",
            state = "Uttarakhand",
            category = PlaceCategory.ACTIVITY,
            rating = 4.7,
            description = "Emerald Himalayan river rapids, evening Ganga aarti, yoga retreats, and suspension bridges.",
            bestSeason = "Sep – Nov, Feb – Apr",
            estimatedCostInr = 13500.0,
            latitude = 30.0869,
            longitude = 78.2676,
            coverTheme = CoverTheme.MOUNTAIN,
            sampleHighlights = listOf("Shivpuri River Rafting", "Triveni Ghat Aarti", "Ram Jhula Walk", "Beatles Ashram")
        ),
        RecommendedPlace(
            id = "kochi_fort",
            name = "Fort Kochi & Backwaters",
            city = "Kochi",
            state = "Kerala",
            category = PlaceCategory.FOOD,
            rating = 4.7,
            description = "Historic Chinese fishing nets, spice-scented lanes, contemporary art cafes, and ferry rides.",
            bestSeason = "Oct – Mar",
            estimatedCostInr = 15500.0,
            latitude = 9.9312,
            longitude = 76.2673,
            coverTheme = CoverTheme.COAST,
            sampleHighlights = listOf("Chinese Fishing Nets", "Jew Town & Mattancherry", "Coastal Seafood Lunch", "Marine Drive Sunset")
        )
    )

    val quickAiPrompts: List<String> = listOf(
        "Plan a 3-day Goa trip under ₹20,000",
        "Best places to visit in Jaipur",
        "Weekend mountain getaway under ₹15,000",
        "Suggest vegetarian cafes in Manali",
        "5-day Kerala itinerary for family",
        "Budget tips for first-time solo travel"
    )

    fun buildBookingLinks(hotelName: String, city: String): List<BookingPlatformLink> {
        val query = Uri.encode("$hotelName $city".trim())
        val cityEncoded = Uri.encode(city.trim())
        return listOf(
            BookingPlatformLink(
                name = "MakeMyTrip",
                url = "https://www.makemytrip.com/hotels/hotel-listing/?city=$cityEncoded&searchText=$query",
                tag = "India Best"
            ),
            BookingPlatformLink(
                name = "Booking.com",
                url = "https://www.booking.com/searchresults.html?ss=$query",
                tag = "Free Cancel"
            ),
            BookingPlatformLink(
                name = "Agoda",
                url = "https://www.agoda.com/search?text=$query",
                tag = "Deals"
            ),
            BookingPlatformLink(
                name = "Goibibo",
                url = "https://www.goibibo.com/hotels/find-hotels-in-$cityEncoded/",
                tag = "Cashback"
            ),
            BookingPlatformLink(
                name = "Google Hotels",
                url = "https://www.google.com/travel/hotels?q=$query",
                tag = "Compare"
            )
        )
    }

    fun cityBookingLinks(city: String): List<BookingPlatformLink> {
        return buildBookingLinks("hotels in", city)
    }
}
