package com.mxw01.printpro.youtube

/**
 * YouTube'un döndürdüğü metin tutarı ("₺50,00", "$5.00", "€10,00" vb.)
 * TL'ye çevirir. YouTubeCurrencyGuide rehberine göre geliştirilmiş.
 * 
 * Desteklenen özellikler:
 * - 40+ ülke para birimi
 * - Sembol çakışması çözümü (CA$, A$, MX$ vs $)
 * - Tüm sayısal formatlar (1,234.56, 1.234,56, 50,00 vb.)
 * - Boşluklu formatlar (SGD 13.98, CHF 10.00)
 * - Üyelik hediyesi sistemi: 1 üyelik = 15 TL
 */
object CurrencyConverter {

    // Güncel kurlar - YouTubeCurrencyGuide rehberine göre
    private val RATES = mapOf(
        // Ana para birimleri
        "TRY" to 1.0,
        "USD" to 34.50,
        "EUR" to 37.80,
        "GBP" to 44.20,
        "JPY" to 0.23,
        "CNY" to 4.80,

        // Amerika kıtası
        "CAD" to 25.40,
        "AUD" to 22.10,
        "NZD" to 21.20,
        "MXN" to 1.98,
        "BRL" to 6.85,
        "ARS" to 0.038,   // Arjantin — volatil
        "CLP" to 0.037,
        "COP" to 0.0083,
        "PEN" to 9.20,
        "CRC" to 0.065,   // Kosta Rika
        "GTQ" to 4.45,    // Guatemala

        // Avrupa
        "CHF" to 38.90,
        "SEK" to 3.18,
        "NOK" to 3.12,
        "DKK" to 5.05,
        "PLN" to 8.75,
        "CZK" to 1.51,
        "HUF" to 0.096,
        "RON" to 7.60,
        "UAH" to 0.83,    // Ukrayna
        "ILS" to 9.45,    // İsrail

        // Asya-Pasifik
        "KRW" to 0.026,
        "INR" to 0.415,
        "HKD" to 4.43,
        "TWD" to 1.08,
        "SGD" to 25.90,
        "THB" to 0.97,
        "PHP" to 0.60,
        "VND" to 0.0014,
        "MYR" to 7.80,    // Malezya Ringgiti
        "IDR" to 0.0022,  // Endonezya Rupisi

        // Orta Doğu - Afrika
        "AED" to 9.39,    // BAE Dirhemi
        "SAR" to 9.20,    // Suudi Riyali
        "ZAR" to 1.88,    // Güney Afrika

        // Diğer
        "RUB" to 0.375,   // Rus Rublesi
        "HRK" to 5.02     // Hırvat Kunası (eski)
    )

    // Sembol → Para Birimi Eşleştirme (UZUNDAN KISAYA SIRALI!)
    private val SYMBOL_MAP = listOf(
        // ÖNCELİKLİ: Çok karakterli semboller (uzundan kısaya sıralı)
        "CA$"  to "CAD",
        "A$"   to "AUD", 
        "MX$"  to "MXN",
        "HK$"  to "HKD",
        "NZ$"  to "NZD",
        "NT$"  to "TWD",
        "S$"   to "SGD",
        "R$"   to "BRL",
        "CHF"  to "CHF",
        "SEK"  to "SEK",
        "NOK"  to "NOK",
        "DKK"  to "DKK",
        "AED"  to "AED",
        "SAR"  to "SAR",
        "COP"  to "COP",
        "ARS"  to "ARS",
        "CLP"  to "CLP",
        "PEN"  to "PEN",
        "MYR"  to "MYR",
        "IDR"  to "IDR",
        "SGD"  to "SGD",  // "SGD 13.98" formatı için
        "lei"  to "RON",
        "zł"   to "PLN",
        "Kč"   to "CZK",
        "Ft"   to "HUF",
        "kr"   to "SEK",  // Belirsiz — SEK varsayılan

        // Tek semboller ($ en son!)
        "₺"   to "TRY",
        "€"   to "EUR",
        "£"   to "GBP",
        "¥"   to "JPY",
        "₩"   to "KRW",
        "₹"   to "INR",
        "₴"   to "UAH",
        "₱"   to "PHP",
        "₫"   to "VND",
        "฿"   to "THB",
        "₡"   to "CRC",
        "₪"   to "ILS",
        "Q"   to "GTQ",
        "R"   to "ZAR",   // Sadece R — en son kontrol et
        "$"   to "USD"    // En son kontrol et — diğer $ önce geldi
    )

    // Üyelik fiyatı (TL cinsinden)
    private const val MEMBERSHIP_PRICE_TL = 15.0

    /**
     * YouTube'dan gelen metin tutarı TL'ye çevir.
     * YouTubeCurrencyGuide rehberine göre geliştirilmiş.
     * 
     * Örnekler: 
     * "₺50,00" → 50.0
     * "$5.00" → 172.5 
     * "CA$20.00" → 508.0
     * "SGD 13.98" → 362.09
     * "¥1,500" → 345.0
     */
    fun fromAmountText(raw: String): Double {
        android.util.Log.d("CurrencyConverter", "🔄 Conversion başladı - Input: '$raw'")
        
        if (raw.isBlank()) {
            android.util.Log.w("CurrencyConverter", "❌ Boş input")
            return 0.0
        }
        
        return try {
            val currency = detectCurrency(raw)
            android.util.Log.d("CurrencyConverter", "💱 Currency detected: '$currency' from '$raw'")
            
            val amount = parseAmount(raw)
            android.util.Log.d("CurrencyConverter", "🔢 Amount parsed: $amount from '$raw'")
            
            val rate = RATES[currency] ?: run {
                android.util.Log.w("CurrencyConverter", "⚠️ Unknown currency '$currency', using USD fallback")
                RATES["USD"] ?: 1.0
            }
            android.util.Log.d("CurrencyConverter", "📊 Rate: $rate for currency '$currency'")
            
            val result = amount * rate
            android.util.Log.d("CurrencyConverter", "✅ Final result: '$raw' → $result TL (amount: $amount, rate: $rate)")
            result
        } catch (e: Exception) {
            android.util.Log.e("CurrencyConverter", "❌ Parse hatası: '$raw' → ${e.message}", e)
            0.0
        }
    }

    /**
     * Para birimi algılama - önce 3 harfli kod, sonra sembol
     */
    private fun detectCurrency(text: String): String {
        // Önce 3 harfli explicit kod ara (örn. "SGD 13.98", "ARS 500")
        val threeLetterMatch = Regex("[A-Z]{3}").find(text)?.value
        if (threeLetterMatch != null && RATES.containsKey(threeLetterMatch)) {
            return threeLetterMatch
        }

        // Sembol eşleştir (uzun semboller önce — SYMBOL_MAP sıralanmış)
        for ((symbol, code) in SYMBOL_MAP) {
            if (text.contains(symbol)) return code
        }

        return "TRY"  // Varsayılan
    }

    /**
     * Sayısal değer çıkarma - tüm formatları destekler
     */
    private fun parseAmount(text: String): Double {
        // Sadece rakam, nokta, virgül ve boşluk bırak
        var digits = text.replace(Regex("[^0-9., ]"), "").trim()

        // Boşlukla ayrılmış binlik (örn. "1 500" veya "Ft1 000")
        if (digits.contains(' ')) {
            digits = digits.replace(" ", "")
        }

        if (digits.isEmpty()) return 0.0

        return when {
            // Hem nokta hem virgül var
            digits.contains(',') && digits.contains('.') -> {
                val lastDot = digits.lastIndexOf('.')
                val lastComma = digits.lastIndexOf(',')
                if (lastDot > lastComma) {
                    // 1,234.56 — İngilizce format
                    digits.replace(",", "").toDoubleOrNull() ?: 0.0
                } else {
                    // 1.234,56 — Avrupa/Türkiye format
                    digits.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
                }
            }

            // Sadece virgül
            digits.contains(',') && !digits.contains('.') -> {
                val parts = digits.split(",")
                when {
                    parts.size == 2 && parts[1].length == 3 ->
                        // "1,500" → binlik
                        digits.replace(",", "").toDoubleOrNull() ?: 0.0
                    parts.size == 2 && parts[1].length <= 2 ->
                        // "50,00" veya "5,5" → ondalık
                        digits.replace(",", ".").toDoubleOrNull() ?: 0.0
                    else ->
                        digits.replace(",", "").toDoubleOrNull() ?: 0.0
                }
            }

            // Sadece nokta
            digits.contains('.') && !digits.contains(',') -> {
                val parts = digits.split(".")
                when {
                    parts.size == 2 && parts[1].length == 3 ->
                        // "1.500" → binlik (Avrupa)
                        digits.replace(".", "").toDoubleOrNull() ?: 0.0
                    else ->
                        // "5.00" → ondalık
                        digits.toDoubleOrNull() ?: 0.0
                }
            }

            // Sadece rakam
            else -> digits.toDoubleOrNull() ?: 0.0
        }
    }

    /**
     * Üyelik hediyesi tutarını TL'ye çevir
     * Örnek: "5 months" → 75.0 TL (5 * 15)
     */
    fun fromMembershipGift(membershipText: String): Double {
        return try {
            val monthsRegex = Regex("(\\d+)\\s*(?:month|ay|mes|mois|monat|месяц|mese|måned)")
            val match = monthsRegex.find(membershipText.lowercase())
            val months = match?.groupValues?.get(1)?.toIntOrNull() ?: 1
            months * MEMBERSHIP_PRICE_TL
        } catch (e: Exception) {
            MEMBERSHIP_PRICE_TL // Varsayılan 1 ay
        }
    }

    fun formatTRY(amount: Double): String = "₺%.2f".format(amount)
    
    /**
     * Para birimi kodundan sembol al
     */
    fun getCurrencySymbol(currencyCode: String): String {
        return SYMBOL_MAP.find { it.second == currencyCode }?.first ?: currencyCode
    }
    
    /**
     * Desteklenen tüm para birimlerini listele
     */
    fun getSupportedCurrencies(): List<String> = RATES.keys.toList()

    /**
     * Test fonksiyonu - geliştirme amaçlı
     * Çeşitli para birimi formatlarını test eder
     */
    fun testConversions(): Map<String, Double> {
        android.util.Log.d("CurrencyConverter", "🧪 Test conversions başladı")
        
        val testCases = mapOf(
            "₺50,00" to 50.0,
            "$5.00" to 172.50,
            "€10,00" to 378.0,
            "CA$20.00" to 508.0,
            "A$15.00" to 331.5,
            "¥1,500" to 345.0,
            "₩5,000" to 130.0,
            "R$25,00" to 171.25,
            "CHF 10.00" to 389.0,
            "SGD 13.98" to 362.09,
            "ARS 500" to 19.0,
            "zł20,00" to 175.0,
            "฿150" to 145.5,
            // Yeni test case'ler
            "£10.00" to 442.0,
            "₹100" to 41.5,
            "HK$50" to 221.5,
            "MX$100" to 198.0,
            "NZ$25" to 530.0
        )
        
        return testCases.mapValues { (input, expected) ->
            val actual = fromAmountText(input)
            val diff = kotlin.math.abs(actual - expected)
            val status = if (diff < 1.0) "✅" else "❌"
            android.util.Log.d("CurrencyTest", "$status $input → $actual TL (beklenen: $expected, fark: $diff)")
            actual
        }.also {
            android.util.Log.d("CurrencyConverter", "🧪 Test conversions tamamlandı")
        }
    }
    
    /**
     * Belirli bir para birimi string'ini test et
     */
    fun testSingleConversion(input: String): Double {
        android.util.Log.d("CurrencyConverter", "🔍 Single test: '$input'")
        val result = fromAmountText(input)
        android.util.Log.d("CurrencyConverter", "🔍 Single test result: '$input' → $result TL")
        return result
    }
}
