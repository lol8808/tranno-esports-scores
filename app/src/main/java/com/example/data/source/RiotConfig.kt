package com.example.data.source

/**
 * Where the Riot Open Access key comes from.
 *
 * One answer: the encrypted store on this device ([RiotKeyStore]). There is no build
 * field and no environment variable any more, so the APK carries no credential and a
 * checked-out tree has none either. The user pastes the key once in Settings; until
 * then [apiKey] is null, which the adapter reports as "needs an access key" rather than
 * as an empty schedule.
 */
object RiotConfig {

    fun apiKey(): String? = RiotKeyStore.key()?.trim()?.takeIf { it.isNotEmpty() }

    /** True when the app has a key it can use, which is what the Settings screen says. */
    fun hasKey(): Boolean = apiKey() != null
}
