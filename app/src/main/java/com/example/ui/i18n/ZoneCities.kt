package com.example.ui.i18n

import com.example.R

/**
 * The city in the timezone line, in the reader's language.
 *
 * The city comes from the zone id ("Africa/Cairo" -> "Cairo"), which is Latin by nature,
 * so it used to print "التوقيت في Cairo" in the middle of an Arabic sentence. Known
 * cities map to a resource; anything else falls back to the Latin name, which is what it
 * is. The abbreviation beside it is already isolated.
 */
private val known: Map<String, Int> = mapOf(
    "cairo" to R.string.zone_city_cairo
)

fun zoneCityRes(city: String): Int? = known[city.trim().lowercase()]
