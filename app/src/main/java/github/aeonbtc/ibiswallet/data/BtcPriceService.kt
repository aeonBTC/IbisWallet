package github.aeonbtc.ibiswallet.data

import android.util.JsonReader
import android.util.Log
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.util.InputLimits
import github.aeonbtc.ibiswallet.util.PreferIpv4Dns
import github.aeonbtc.ibiswallet.util.SocksProxyHostnameDns
import github.aeonbtc.ibiswallet.util.readerWithLimit
import github.aeonbtc.ibiswallet.util.stringWithLimit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Service for fetching BTC/USD price from various sources
 */
class BtcPriceService {
    data class HistoricalPricePoint(
        val time: Long,
        val price: Double,
    )

    companion object {
        data class FiatCurrencyOption(
            val code: String,
            val name: String,
        )

        private const val TAG = "BtcPriceService"
        private const val MEMPOOL_PRICE_URL = "https://mempool.space/api/v1/prices"
        private const val MEMPOOL_HISTORICAL_PRICE_URL = "https://mempool.space/api/v1/historical-price"
        private const val MEMPOOL_ONION_PRICE_URL =
            "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/api/v1/prices"
        private const val MEMPOOL_ONION_HISTORICAL_PRICE_URL =
            "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/api/v1/historical-price"
        private const val COINGECKO_PRICE_URL = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies="
        private const val YADIO_BASE_URL = "https://api.yadio.io"
        private const val YADIO_HISTORICAL_RANGE_DAYS = 365
        private const val CONNECT_TIMEOUT_SECONDS = 10L
        private const val TIMEOUT_SECONDS = 15L
        private const val DEFAULT_HISTORICAL_POINT_CAPACITY = 1024
        private val yadioHistoricalDateFormatter =
            DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US)
        private const val TOR_TIMEOUT_SECONDS = 30L
        private const val TOR_PROXY_HOST = "127.0.0.1"

        private val mempoolFiatOptions =
            listOf(
                FiatCurrencyOption("USD", "US Dollar"),
                FiatCurrencyOption("EUR", "Euro"),
                FiatCurrencyOption("GBP", "British Pound Sterling"),
                FiatCurrencyOption("CAD", "Canadian Dollar"),
                FiatCurrencyOption("CHF", "Swiss Franc"),
                FiatCurrencyOption("AUD", "Australian Dollar"),
                FiatCurrencyOption("JPY", "Japanese Yen"),
            )

        private val coinGeckoFiatOptions =
            listOf(
                FiatCurrencyOption("USD", "US Dollar"),
                FiatCurrencyOption("EUR", "Euro"),
                FiatCurrencyOption("GBP", "British Pound Sterling"),
                FiatCurrencyOption("CAD", "Canadian Dollar"),
                FiatCurrencyOption("CHF", "Swiss Franc"),
                FiatCurrencyOption("AUD", "Australian Dollar"),
                FiatCurrencyOption("JPY", "Japanese Yen"),
                FiatCurrencyOption("AED", "United Arab Emirates Dirham"),
                FiatCurrencyOption("AMD", "Armenian Dram"),
                FiatCurrencyOption("ARS", "Argentine Peso"),
                FiatCurrencyOption("BAM", "Bosnia and Herzegovina Convertible Mark"),
                FiatCurrencyOption("BDT", "Bangladeshi Taka"),
                FiatCurrencyOption("BHD", "Bahraini Dinar"),
                FiatCurrencyOption("BMD", "Bermudian Dollar"),
                FiatCurrencyOption("BRL", "Brazil Real"),
                FiatCurrencyOption("CLP", "Chilean Peso"),
                FiatCurrencyOption("COP", "Colombian Peso"),
                FiatCurrencyOption("CRC", "Costa Rican Colón"),
                FiatCurrencyOption("CZK", "Czech Koruna"),
                FiatCurrencyOption("DKK", "Danish Krone"),
                FiatCurrencyOption("DOP", "Dominican Peso"),
                FiatCurrencyOption("GEL", "Georgian Lari"),
                FiatCurrencyOption("GTQ", "Guatemalan Quetzal"),
                FiatCurrencyOption("HKD", "Hong Kong Dollar"),
                FiatCurrencyOption("HNL", "Honduran Lempira"),
                FiatCurrencyOption("HUF", "Hungarian Forint"),
                FiatCurrencyOption("ILS", "Israeli New Shekel"),
                FiatCurrencyOption("INR", "Indian Rupee"),
                FiatCurrencyOption("KES", "Kenyan Shilling"),
                FiatCurrencyOption("KWD", "Kuwaiti Dinar"),
                FiatCurrencyOption("LBP", "Lebanese Pound"),
                FiatCurrencyOption("LKR", "Sri Lankan Rupee"),
                FiatCurrencyOption("MMK", "Burmese Kyat"),
                FiatCurrencyOption("MXN", "Mexican Peso"),
                FiatCurrencyOption("MYR", "Malaysian Ringgit"),
                FiatCurrencyOption("NGN", "Nigerian Naira"),
                FiatCurrencyOption("NOK", "Norwegian Krone"),
                FiatCurrencyOption("NZD", "New Zealand Dollar"),
                FiatCurrencyOption("PEN", "Peruvian Sol"),
                FiatCurrencyOption("PHP", "Philippine Peso"),
                FiatCurrencyOption("PKR", "Pakistani Rupee"),
                FiatCurrencyOption("PLN", "Polish Zloty"),
                FiatCurrencyOption("RON", "Romanian Leu"),
                FiatCurrencyOption("SAR", "Saudi Riyal"),
                FiatCurrencyOption("SEK", "Swedish Krona"),
                FiatCurrencyOption("SGD", "Singapore Dollar"),
                FiatCurrencyOption("SVC", "Salvadoran Colón"),
                FiatCurrencyOption("THB", "Thai Baht"),
                FiatCurrencyOption("TRY", "Turkish Lira"),
                FiatCurrencyOption("UAH", "Ukrainian Hryvnia"),
                FiatCurrencyOption("VEF", "Venezuelan bolivar fuerte"),
                FiatCurrencyOption("VND", "Vietnamese dong"),
                FiatCurrencyOption("XDR", "IMF Special Drawing Rights"),
                FiatCurrencyOption("ZAR", "South African Rand"),
                FiatCurrencyOption("ZMW", "Zambian Kwacha"),
            )

        fun getSupportedFiatCurrencies(source: String): List<FiatCurrencyOption> =
            when (source) {
                SecureStorage.PRICE_SOURCE_MEMPOOL,
                SecureStorage.PRICE_SOURCE_MEMPOOL_ONION,
                -> mempoolFiatOptions

                SecureStorage.PRICE_SOURCE_COINGECKO -> coinGeckoFiatOptions
                SecureStorage.PRICE_SOURCE_YADIO -> yadioFiatOptions
                else -> emptyList()
            }

        fun sanitizeFiatCurrency(
            source: String,
            currencyCode: String?,
        ): String {
            val normalized = currencyCode?.uppercase(Locale.US)
            return getSupportedFiatCurrencies(source)
                .firstOrNull { it.code == normalized }
                ?.code
                ?: SecureStorage.DEFAULT_PRICE_CURRENCY
        }

        fun resolveHistoricalPrice(
            prices: List<HistoricalPricePoint>,
            timestamp: Long,
        ): Double? {
            if (prices.isEmpty() || timestamp <= 0L) return null

            var low = 0
            var high = prices.lastIndex
            var bestIndex = -1

            while (low <= high) {
                val mid = (low + high) ushr 1
                if (prices[mid].time <= timestamp) {
                    bestIndex = mid
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }

            return when {
                bestIndex >= 0 -> prices[bestIndex].price
                else -> prices.firstOrNull()?.price
            }
        }
    }

    private val client =
        OkHttpClient.Builder()
            .dns(PreferIpv4Dns)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    private fun torClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(TOR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TOR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TOR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .proxy(
                Proxy(
                    Proxy.Type.SOCKS,
                    InetSocketAddress(
                        TOR_PROXY_HOST,
                        github.aeonbtc.ibiswallet.tor.TorManager.socksPort(),
                    ),
                ),
            )
            .dns(SocksProxyHostnameDns)
            .build()

    /**
     * Fetch BTC/USD price from mempool.space
     * @return Price in USD or null on failure
     */
    suspend fun fetchFromMempool(currencyCode: String): Double? =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(MEMPOOL_PRICE_URL)
                        .header("Accept", "application/json")
                        .build()

                val response = client.newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Mempool price fetch failed - ${it.code}")
                        return@withContext null
                    }

                    val body = it.body.stringWithLimit(InputLimits.SMALL_JSON_BYTES)
                    if (body.isEmpty()) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Mempool price response empty")
                        return@withContext null
                    }

                    val json = JSONObject(body)
                    val price = json.optDouble(currencyCode.uppercase(Locale.US), -1.0)

                    if (price > 0) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Mempool price - $price $currencyCode")
                        price
                    } else {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Invalid price from Mempool")
                        null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching from Mempool", e)
                null
            }
        }

    /**
     * Fetch BTC/USD price from mempool.space via Tor (.onion)
     * @return Price in USD or null on failure
     */
    suspend fun fetchFromMempoolOnion(currencyCode: String): Double? =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(MEMPOOL_ONION_PRICE_URL)
                        .header("Accept", "application/json")
                        .build()

                val response = torClient().newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Mempool onion price fetch failed - ${it.code}")
                        return@withContext null
                    }

                    val body = it.body.stringWithLimit(InputLimits.SMALL_JSON_BYTES)
                    if (body.isEmpty()) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Mempool onion price response empty")
                        return@withContext null
                    }

                    val json = JSONObject(body)
                    val price = json.optDouble(currencyCode.uppercase(Locale.US), -1.0)

                    if (price > 0) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Mempool onion price - $price $currencyCode")
                        price
                    } else {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Invalid price from Mempool onion")
                        null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching from Mempool onion", e)
                null
            }
        }

    suspend fun fetchHistoricalSeriesFromMempool(
        currencyCode: String,
        oldestNeededTimestamp: Long? = null,
    ): List<HistoricalPricePoint> =
        fetchHistoricalSeries(
            url = MEMPOOL_HISTORICAL_PRICE_URL,
            currencyCode = currencyCode,
            client = client,
            logLabel = "Mempool historical price",
            oldestNeededTimestamp = oldestNeededTimestamp,
        )

    suspend fun fetchHistoricalSeriesFromMempoolOnion(
        currencyCode: String,
        oldestNeededTimestamp: Long? = null,
    ): List<HistoricalPricePoint> =
        fetchHistoricalSeries(
            url = MEMPOOL_ONION_HISTORICAL_PRICE_URL,
            currencyCode = currencyCode,
            client = torClient(),
            logLabel = "Mempool onion historical price",
            oldestNeededTimestamp = oldestNeededTimestamp,
        )

    suspend fun fetchFromYadio(currencyCode: String): Double? =
        withContext(Dispatchers.IO) {
            try {
                val normalizedCurrency = currencyCode.uppercase(Locale.US)
                val request =
                    Request.Builder()
                        .url("$YADIO_BASE_URL/rate/$normalizedCurrency/BTC")
                        .header("Accept", "application/json")
                        .build()

                val response = client.newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Yadio price fetch failed - ${it.code}")
                        return@withContext null
                    }

                    val body = it.body.stringWithLimit(InputLimits.SMALL_JSON_BYTES)
                    if (body.isEmpty()) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Yadio price response empty")
                        return@withContext null
                    }

                    val price = JSONObject(body).optDouble("rate", -1.0)
                    if (price > 0) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Yadio price - $price $normalizedCurrency")
                        price
                    } else {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Invalid price from Yadio")
                        null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching from Yadio", e)
                null
            }
        }

    suspend fun fetchHistoricalSeriesFromYadio(currencyCode: String): List<HistoricalPricePoint> =
        withContext(Dispatchers.IO) {
            try {
                val normalizedCurrency = currencyCode.uppercase(Locale.US)
                val request =
                    Request.Builder()
                        .url("$YADIO_BASE_URL/hist/$YADIO_HISTORICAL_RANGE_DAYS/$normalizedCurrency")
                        .header("Accept", "application/json")
                        .build()

                val response = client.newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Yadio historical price fetch failed - ${it.code}")
                        return@withContext emptyList()
                    }

                    val body = it.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES)
                    if (body.isEmpty()) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Yadio historical price response empty")
                        return@withContext emptyList()
                    }

                    val entries = JSONArray(body)
                    val series =
                        buildList {
                            for (index in 0 until entries.length()) {
                                val entry = entries.optJSONObject(index) ?: continue
                                val time = parseYadioHistoricalDate(entry.optString("date")) ?: continue
                                val price = entry.optDouble("avg24h", -1.0)
                                if (price > 0.0) {
                                    add(HistoricalPricePoint(time = time, price = price))
                                }
                            }
                        }.sortedBy(HistoricalPricePoint::time)

                    if (BuildConfig.DEBUG) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Yadio historical price points loaded - ${series.size} $normalizedCurrency")
                    }
                    series
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching Yadio historical price", e)
                emptyList()
            }
        }

    private fun parseYadioHistoricalDate(date: String): Long? {
        if (date.isBlank()) return null
        return try {
            LocalDate.parse(date, yadioHistoricalDateFormatter)
                .atStartOfDay(ZoneOffset.UTC)
                .toEpochSecond()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /**
     * Fetch BTC/USD price from CoinGecko
     * @return Price in USD or null on failure
     */
    suspend fun fetchFromCoinGecko(currencyCode: String): Double? =
        withContext(Dispatchers.IO) {
            try {
                val normalizedCurrency = currencyCode.lowercase(Locale.US)
                val request =
                    Request.Builder()
                        .url("$COINGECKO_PRICE_URL$normalizedCurrency")
                        .header("Accept", "application/json")
                        .build()

                val response = client.newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "CoinGecko price fetch failed - ${it.code}")
                        return@withContext null
                    }

                    val body = it.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES)
                    if (body.isEmpty()) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "CoinGecko price response empty")
                        return@withContext null
                    }

                    // Response format - {"bitcoin":{"usd":12345.67}}
                    val json = JSONObject(body)
                    val bitcoin = json.optJSONObject("bitcoin")
                    val price = bitcoin?.optDouble(normalizedCurrency, -1.0) ?: -1.0

                    if (price > 0) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "CoinGecko price - $price $currencyCode")
                        price
                    } else {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Invalid price from CoinGecko")
                        null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching from CoinGecko", e)
                null
            }
        }

    private suspend fun fetchHistoricalSeries(
        url: String,
        currencyCode: String,
        client: OkHttpClient,
        logLabel: String,
        oldestNeededTimestamp: Long? = null,
    ): List<HistoricalPricePoint> =
        withContext(Dispatchers.IO) {
            try {
                val normalizedCurrency = currencyCode.uppercase(Locale.US)
                val request =
                    Request.Builder()
                        .url("$url?currency=$normalizedCurrency")
                        .header("Accept", "application/json")
                        .build()

                val response = client.newCall(request).execute()

                response.use {
                    if (!it.isSuccessful) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "$logLabel fetch failed - ${it.code}")
                        return@withContext emptyList()
                    }

                    val body = it.body
                    val series =
                        parseHistoricalPriceSeries(
                            reader = body.byteStream().readerWithLimit(InputLimits.LARGE_JSON_BYTES),
                            currencyCode = normalizedCurrency,
                            stopAtOrBeforeTimestamp = oldestNeededTimestamp,
                        )

                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "$logLabel points loaded - ${series.size} $normalizedCurrency")
                    }
                    series
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error fetching $logLabel", e)
                emptyList()
            }
        }

    /**
     * Streams the `{"prices":[{"time":...,"USD":...}]}` payload instead of materialising a
     * [JSONObject] per point. Mempool.space returns the full history (tens of thousands of
     * points, ~900 KB) newest-first, so once we pass [stopAtOrBeforeTimestamp] every
     * remaining point is older than the oldest transaction and can never be selected by
     * [resolveHistoricalPrice]. Closing the reader there aborts the transfer early, which
     * is what makes enabling historical pricing feel instant for recent wallets.
     */
    private fun parseHistoricalPriceSeries(
        reader: java.io.Reader,
        currencyCode: String,
        stopAtOrBeforeTimestamp: Long?,
    ): List<HistoricalPricePoint> {
        val points = ArrayList<HistoricalPricePoint>(DEFAULT_HISTORICAL_POINT_CAPACITY)
        var previousTime = Long.MAX_VALUE
        var descending = true
        var sawPoint = false
        var done = false
        JsonReader(reader).use { json ->
            json.beginObject()
            while (json.hasNext() && !done) {
                if (json.nextName() != "prices") {
                    json.skipValue()
                    continue
                }
                json.beginArray()
                while (json.hasNext() && !done) {
                    val point = readHistoricalPricePoint(json, currencyCode) ?: continue
                    if (sawPoint && point.time > previousTime) descending = false
                    sawPoint = true
                    previousTime = point.time
                    points += point
                    if (points.size > 1 &&
                        descending &&
                        stopAtOrBeforeTimestamp != null &&
                        point.time <= stopAtOrBeforeTimestamp
                    ) {
                        done = true
                    }
                }
            }
        }
        return points.sortedBy(HistoricalPricePoint::time)
    }

    private fun readHistoricalPricePoint(
        json: JsonReader,
        currencyCode: String,
    ): HistoricalPricePoint? {
        json.beginObject()
        var time = 0L
        var price = -1.0
        while (json.hasNext()) {
            when (json.nextName()) {
                "time" -> time = json.nextLong()
                currencyCode -> price = json.nextDouble()
                else -> json.skipValue()
            }
        }
        json.endObject()
        return if (time > 0L && price > 0.0) {
            HistoricalPricePoint(time = time, price = price)
        } else {
            null
        }
    }
}
