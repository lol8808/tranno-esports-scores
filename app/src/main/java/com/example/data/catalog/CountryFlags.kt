package com.example.data.catalog

import java.util.Locale

/**
 * National sides, and the flag that is their mark.
 *
 * A country fixture on a scores board reads EGY, RSA, NZL - and a flag is the mark every
 * other scores app puts there. The provider gives a national team a three-letter code and
 * no crest, so the letters were the only thing left to draw.
 *
 * Two rules make this safe:
 *
 *  - The country is identified by its NAME, not by the code. Provider codes are not IOC
 *    codes and not ISO codes: this feed tags Indonesia "IND", which is India in the IOC
 *    scheme. A map keyed on the code would have painted the Indian flag on Indonesia.
 *    The name is the thing the source states in full, so the name is what is matched.
 *  - The match is exact, on the whole name. "InterActive Philippines" is a club that
 *    contains a country's name; it is not one, and it does not match. When in doubt the
 *    tile stays, because a wrong flag on a club is worse than letters.
 *
 * Images come from flagcdn.com: keyless, no attribution required, PNG at a fixed width.
 * FLAG_WIDTH_PX is 80, which covers 24dp at 3x (72px) with a little headroom.
 */
object CountryFlags {

    /** The flag asset width requested. 24dp at 3x needs 72px; 80 is the next size up. */
    const val FLAG_WIDTH_PX = 80

    /**
     * Country name as the source prints it, to ISO 3166-1 alpha-2, which is what the flag
     * host keys on. The provider's own tag is in the comment beside each entry, because
     * the difference between it and the country it names is the trap this table avoids.
     */
    private val isoByName: Map<String, String> = mapOf(
        // The twelve national sides in the Dota feed at the time of writing.
        "belarus" to "by",           // BLR
        "chile" to "cl",             // CHI
        "egypt" to "eg",             // EGY
        "greece" to "gr",            // GRE
        "indonesia" to "id",         // IND, which is not India
        "kazakhstan" to "kz",        // KAZ
        "mongolia" to "mn",          // MGL
        "new zealand" to "nz",       // NZL
        "north macedonia" to "mk",   // MKD
        "south africa" to "za",      // RSA
        "venezuela" to "ve",         // VEN
        // The rest of the countries a national-team fixture is likely to name.
        "argentina" to "ar",
        "australia" to "au",
        "austria" to "at",
        "azerbaijan" to "az",
        "bangladesh" to "bd",
        "belgium" to "be",
        "bolivia" to "bo",
        "bosnia and herzegovina" to "ba",
        "brazil" to "br",
        "bulgaria" to "bg",
        "cambodia" to "kh",
        "canada" to "ca",
        "china" to "cn",
        "colombia" to "co",
        "costa rica" to "cr",
        "croatia" to "hr",
        "cuba" to "cu",
        "czechia" to "cz",
        "denmark" to "dk",
        "dominican republic" to "do",
        "ecuador" to "ec",
        "estonia" to "ee",
        "finland" to "fi",
        "france" to "fr",
        "georgia" to "ge",
        "germany" to "de",
        "ghana" to "gh",
        "guatemala" to "gt",
        "hong kong" to "hk",
        "hungary" to "hu",
        "iceland" to "is",
        "india" to "in",
        "iran" to "ir",
        "iraq" to "iq",
        "ireland" to "ie",
        "israel" to "il",
        "italy" to "it",
        "japan" to "jp",
        "jordan" to "jo",
        "kenya" to "ke",
        "korea" to "kr",
        "kuwait" to "kw",
        "kyrgyzstan" to "kg",
        "latvia" to "lv",
        "lebanon" to "lb",
        "lithuania" to "lt",
        "malaysia" to "my",
        "mexico" to "mx",
        "moldova" to "md",
        "montenegro" to "me",
        "morocco" to "ma",
        "myanmar" to "mm",
        "nepal" to "np",
        "netherlands" to "nl",
        "nigeria" to "ng",
        "norway" to "no",
        "pakistan" to "pk",
        "panama" to "pa",
        "paraguay" to "py",
        "peru" to "pe",
        "philippines" to "ph",
        "poland" to "pl",
        "portugal" to "pt",
        "qatar" to "qa",
        "romania" to "ro",
        "russia" to "ru",
        "saudi arabia" to "sa",
        "senegal" to "sn",
        "serbia" to "rs",
        "singapore" to "sg",
        "slovakia" to "sk",
        "slovenia" to "si",
        "south korea" to "kr",
        "spain" to "es",
        "sri lanka" to "lk",
        "sweden" to "se",
        "switzerland" to "ch",
        "taiwan" to "tw",
        "tajikistan" to "tj",
        "thailand" to "th",
        "tunisia" to "tn",
        "turkey" to "tr",
        "turkmenistan" to "tm",
        "uganda" to "ug",
        "ukraine" to "ua",
        "united arab emirates" to "ae",
        "united kingdom" to "gb",
        "united states" to "us",
        "uruguay" to "uy",
        "uzbekistan" to "uz",
        "vietnam" to "vn",
        "zimbabwe" to "zw"
    )

    /** The two-letter country code for a team name, or null when the name is not a country. */
    fun isoFor(teamName: String): String? = isoByName[normalize(teamName)]

    /**
     * The flag image for a team name, or null when this is not a national side.
     *
     * Null is the common answer and the safe one: a club keeps its crest, and a team with
     * no mark at all keeps its letters.
     */
    fun flagUrlFor(teamName: String): String? =
        isoFor(teamName)?.let { "https://flagcdn.com/w$FLAG_WIDTH_PX/$it.png" }

    /** A name match is exact: case, surrounding space and repeated spaces are the only slack. */
    private fun normalize(name: String): String =
        name.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
}
