package com.etrisad.zenith.ui.screens.search

import java.text.Normalizer
import java.util.Locale
import kotlin.math.min

/**
 * Fully offline, deterministic search engine supporting both standard keyword search
 * and natural-language "describe a feature" queries without any AI/network calls.
 */
object SettingsSearchEngine {

    private val stopWords: Set<String> = setOf(
        // English filler words
        "a", "an", "and", "are", "as", "at", "be", "but", "by", "can", "do", "does",
        "for", "from", "get", "have", "how", "i", "if", "in", "into", "is", "it",
        "its", "just", "like", "make", "me", "my", "need", "of", "on", "or", "out",
        "please", "set", "should", "show", "so", "some", "that", "the", "their",
        "them", "there", "this", "to", "too", "up", "use", "using", "want", "way",
        "what", "when", "where", "which", "who", "will", "with", "would", "you", "your",
        "feature", "setting", "settings", "option", "menu", "app", "apps", "phone",
        // Indonesian filler words
        "ada", "agar", "aku", "atau", "bagaimana", "biar", "bisa", "buat", "cara",
        "dan", "dari", "dengan", "di", "fitur", "gimana", "hp", "ingin", "ini", "itu",
        "jadi", "jika", "kalau", "ke", "ketika", "mau", "menu", "nya", "opsi", "pada",
        "pengaturan", "saat", "saya", "supaya", "untuk", "yang", "aplikasi"
    )

    /**
     * Offline concept thesaurus mapping everyday words (English & Indonesian)
     * to canonical concept tags for zero-AI feature description matching.
     */
    private val conceptLexicon: Map<String, Set<String>> = mapOf(
        "block" to setOf(
            "block", "blocker", "blocking", "restrict", "restriction", "ban", "stop",
            "prevent", "limit", "forbid", "deny", "shield", "disallow", "disable",
            "blokir", "larang", "hentikan", "henti", "cegah", "batasi", "batas", "tahan"
        ),
        "short_video" to setOf(
            "reel", "reels", "short", "shorts", "tiktok", "swipe", "scroll", "scrolling",
            "doomscroll", "doomscrolling", "endless", "feed", "video", "youtube", "instagram",
            "pendek", "gulir", "candu"
        ),
        "sleep" to setOf(
            "bedtime", "sleep", "sleeping", "night", "wind", "rest", "insomnia", "late",
            "midnight", "tidur", "malam", "istirahat", "begadang"
        ),
        "wake" to setOf(
            "alarm", "wake", "wakeup", "morning", "clock", "ring", "snooze", "neurowake",
            "mission", "shake", "bangun", "pagi", "dering"
        ),
        "eyes" to setOf(
            "eye", "eyes", "vision", "blink", "strain", "eyecare", "202020", "tired",
            "look", "mata", "lelah", "pandangan", "silau"
        ),
        "pause" to setOf(
            "pause", "delay", "wait", "waiting", "breathe", "breath", "breathing", "mindful",
            "gateway", "friction", "challenge", "puzzle", "task", "typing", "type", "walk",
            "step", "steps", "math", "count", "counting", "qr", "nfc", "slide", "switch",
            "tunggu", "nafas", "napas", "jeda", "tantangan", "hitung", "jalan", "ketik"
        ),
        "uninstall" to setOf(
            "uninstall", "uninstalling", "tamper", "admin", "administrator", "pin", "cheat",
            "cheating", "delete", "remove", "protect", "protection", "bypass",
            "hapus", "copot", "curang", "aman", "keamanan", "sandi"
        ),
        "lockdown" to setOf(
            "lockdown", "strict", "lock", "hard", "force", "edit", "freeze", "immutable",
            "ketat", "kunci", "paksa", "ubah", "terkunci"
        ),
        "pomodoro" to setOf(
            "pomodoro", "study", "studying", "work", "working", "session", "deep", "timer",
            "focus", "countdown", "countup", "stopwatch", "infinite", "interval", "belajar",
            "kerja", "sesi", "fokus"
        ),
        "audio" to setOf(
            "audio", "music", "sound", "media", "spotify", "playback", "mute", "silence",
            "song", "lagu", "musik", "suara", "hening", "matikan"
        ),
        "website" to setOf(
            "website", "websites", "web", "browser", "chrome", "site", "sites", "url",
            "domain", "domains", "adult", "nsfw", "porn", "keyword", "keywords", "internet",
            "situs", "dewasa", "kata", "peramban"
        ),
        "theme" to setOf(
            "theme", "dark", "light", "color", "colour", "colors", "material", "wallpaper",
            "dynamic", "expressive", "glow", "balls", "gradient", "ambient", "appearance",
            "tema", "gelap", "terang", "warna", "tampilan"
        ),
        "font" to setOf(
            "font", "fonts", "text", "typeface", "typography", "nunito", "flex", "gsflex",
            "variable", "weight", "width", "huruf", "tulisan", "gaya"
        ),
        "navigation" to setOf(
            "floating", "tab", "tabs", "bar", "bottom", "nav", "navbar", "navigation",
            "layout", "transition", "transitions", "animation", "animations", "speed",
            "motion", "animasi", "navigasi", "melayang", "bawah"
        ),
        "language" to setOf(
            "language", "languages", "translate", "translation", "translations", "locale",
            "english", "indonesia", "indonesian", "russian", "bahasa", "terjemahan", "terjemah"
        ),
        "backup" to setOf(
            "backup", "restore", "export", "import", "save", "sync", "database", "file",
            "folder", "cloud", "local", "recover", "cadangan", "cadangkan", "pulihkan", "simpan"
        ),
        "battery" to setOf(
            "battery", "performance", "power", "lag", "slow", "fast", "responsive", "cpu",
            "polling", "charge", "charging", "drain", "saver", "baterai", "hemat", "performa",
            "cepat", "lambat", "cas"
        ),
        "privacy" to setOf(
            "privacy", "private", "hide", "hidden", "incognito", "secret", "exclude",
            "excluded", "exclusion", "track", "tracking", "accessibility", "sembunyi",
            "sembunyikan", "privasi", "rahasia", "kecualikan", "lacak"
        ),
        "notification" to setOf(
            "notification", "notifications", "notif", "alert", "alerts", "intercept",
            "banner", "status", "reminder", "reminders", "notifikasi", "pemberitahuan", "pengingat"
        ),
        "overlay" to setOf(
            "overlay", "pill", "hud", "bubble", "popup", "glimpse", "floating", "opacity",
            "transparent", "fullscreen", "screen", "mengambang", "transparan", "layar"
        ),
        "redirect" to setOf(
            "redirect", "switch", "instead", "alternative", "replace", "swap", "open",
            "productive", "alihkan", "ganti", "pindah", "pengganti"
        ),
        "break_time" to setOf(
            "grace", "break", "emergency", "recharge", "cooldown", "allowance", "free",
            "reopen", "darurat", "kelonggaran", "istirahat", "buka"
        ),
        "stats" to setOf(
            "stat", "stats", "usage", "screentime", "history", "graph", "chart", "recap",
            "wrapped", "report", "insight", "insights", "trend", "daily", "weekly", "monthly",
            "duration", "statistik", "riwayat", "grafik", "laporan", "durasi", "rekap", "harian"
        ),
        "gamification" to setOf(
            "streak", "streaks", "level", "xp", "achievement", "achievements", "badge",
            "trophy", "profile", "avatar", "banner", "reward", "incentive", "goal", "goals",
            "target", "pencapaian", "profil", "hadiah", "tujuan"
        ),
        "category" to setOf(
            "category", "categories", "group", "groups", "folder", "tag", "label", "social",
            "game", "games", "kategori", "kelompok"
        ),
        "calendar" to setOf(
            "calendar", "event", "events", "schedule", "schedules", "meeting", "jadwal",
            "kalender", "acara", "rutinitas"
        ),
        "permission" to setOf(
            "permission", "permissions", "access", "grant", "dnd", "accessibility", "system",
            "izin", "akses"
        ),
        "whitelist" to setOf(
            "whitelist", "blacklist", "bypass", "allow", "allowed", "exempt", "skip",
            "daftar", "putih", "hitam", "izinkan", "lewati"
        ),
        "help" to setOf(
            "help", "guide", "guided", "onboarding", "tutorial", "info", "about", "update",
            "changelog", "diagnostic", "diagnostics", "bug", "debug", "bantuan", "panduan",
            "tentang", "pembaruan"
        )
    )

    private val rawLexiconWords: Set<String> by lazy {
        conceptLexicon.values.flatten().toHashSet()
    }

    private val wordToConcepts: Map<String, Set<String>> by lazy {
        val map = HashMap<String, MutableSet<String>>()
        for ((concept, words) in conceptLexicon) {
            for (word in words) {
                map.getOrPut(word) { LinkedHashSet() }.add(concept)
                val stemmed = stem(word)
                if (stemmed.length >= 3) {
                    map.getOrPut(stemmed) { LinkedHashSet() }.add(concept)
                }
            }
        }
        map
    }

    fun search(
        query: String,
        items: List<SearchableFeature>,
        includeDeveloper: Boolean = false
    ): List<SearchResult> {
        val cleaned = normalizeText(query)
        if (cleaned.isBlank()) return emptyList()

        val rawTokens = tokenize(cleaned)
        if (rawTokens.isEmpty()) return emptyList()

        val meaningfulTokens = rawTokens.filter { it !in stopWords }.ifEmpty { rawTokens }
        val stemmedQueryTokens = meaningfulTokens.map { stem(it) }.distinct()
        val queryConcepts = extractConcepts(meaningfulTokens)

        val results = ArrayList<SearchResult>()

        for (item in items) {
            if (item.requiresDeveloperMode && !includeDeveloper) continue

            val scored = scoreItem(
                cleanedQuery = cleaned,
                rawTokens = rawTokens,
                meaningfulTokens = meaningfulTokens,
                stemmedQueryTokens = stemmedQueryTokens,
                queryConcepts = queryConcepts,
                item = item
            )
            if (scored != null) {
                results.add(scored)
            }
        }

        return results.sortedWith(
            compareByDescending<SearchResult> { it.score }
                .thenBy { it.item.title.lowercase(Locale.ROOT) }
        )
    }

    private fun scoreItem(
        cleanedQuery: String,
        rawTokens: List<String>,
        meaningfulTokens: List<String>,
        stemmedQueryTokens: List<String>,
        queryConcepts: Set<String>,
        item: SearchableFeature
    ): SearchResult? {
        val titleNorm = normalizeText(item.title)
        val subtitleNorm = normalizeText(item.subtitle)
        val breadcrumbNorm = normalizeText(item.breadcrumb)
        val keywordNorms = item.keywords.map { normalizeText(it) }
        val intentNorms = item.intents.map { it to normalizeText(it) }

        val titleTokens = tokenize(titleNorm)
        val titleStems = titleTokens.map { stem(it) }.toSet()
        val subtitleTokens = tokenize(subtitleNorm)
        val subtitleStems = subtitleTokens.map { stem(it) }.toSet()
        val breadcrumbTokens = tokenize(breadcrumbNorm)
        val keywordTokens = keywordNorms.flatMap { tokenize(it) }
        val keywordStems = keywordTokens.map { stem(it) }.toSet()

        var directScore = 0
        var descriptionScore = 0

        // 1. Direct phrase matches on title & keywords
        when {
            titleNorm == cleanedQuery -> directScore += 1200
            titleNorm.startsWith(cleanedQuery) -> directScore += 880
            cleanedQuery.length >= 2 && titleNorm.contains(cleanedQuery) -> directScore += 620
        }

        for (kw in keywordNorms) {
            when {
                kw == cleanedQuery -> {
                    directScore += 740
                    break
                }
                kw.startsWith(cleanedQuery) && cleanedQuery.length >= 2 -> {
                    directScore += 480
                    break
                }
                cleanedQuery.length >= 3 && kw.contains(cleanedQuery) -> {
                    directScore += 320
                    break
                }
            }
        }

        // 2. Direct phrase match in subtitle or intent descriptions
        if (cleanedQuery.length >= 3 && subtitleNorm.contains(cleanedQuery)) {
            descriptionScore += 320
        }

        var bestIntentText: String? = null
        var bestIntentScore = 0

        for ((originalIntent, intentNorm) in intentNorms) {
            var intentLocalScore = 0
            if (cleanedQuery.length >= 3 && intentNorm.contains(cleanedQuery)) {
                intentLocalScore += 360
            }
            val intentTokens = tokenize(intentNorm).filter { it !in stopWords }
            val intentStems = intentTokens.map { stem(it) }.toSet()
            var intentTokenHits = 0
            for (qToken in meaningfulTokens) {
                val qStem = stem(qToken)
                when {
                    qToken in intentTokens || qStem in intentStems -> {
                        intentLocalScore += 75
                        intentTokenHits++
                    }
                    intentTokens.any { it.startsWith(qToken) && qToken.length >= 3 } -> {
                        intentLocalScore += 50
                        intentTokenHits++
                    }
                    intentTokens.any { isFuzzyMatch(qToken, it) } -> {
                        intentLocalScore += 35
                        intentTokenHits++
                    }
                }
            }
            if (meaningfulTokens.size >= 2 && intentTokenHits > 0) {
                val ratio = intentTokenHits.toFloat() / meaningfulTokens.size.toFloat()
                intentLocalScore += (ratio * 140f).toInt()
            }
            if (intentLocalScore > bestIntentScore) {
                bestIntentScore = intentLocalScore
                bestIntentText = originalIntent
            }
        }
        descriptionScore += bestIntentScore

        // 3. Token-by-token scoring across all fields
        var matchedMeaningfulCount = 0
        for (qToken in meaningfulTokens) {
            val qStem = stem(qToken)
            var tokenMatched = false

            // Title match
            when {
                qToken in titleTokens || qStem in titleStems -> {
                    directScore += 210
                    tokenMatched = true
                }
                titleTokens.any { it.startsWith(qToken) && qToken.length >= 2 } -> {
                    directScore += 155
                    tokenMatched = true
                }
                titleTokens.any { isFuzzyMatch(qToken, it) } -> {
                    directScore += 105
                    tokenMatched = true
                }
            }

            // Keyword match
            when {
                qToken in keywordTokens || qStem in keywordStems -> {
                    directScore += 165
                    tokenMatched = true
                }
                keywordTokens.any { it.startsWith(qToken) && qToken.length >= 3 } -> {
                    directScore += 115
                    tokenMatched = true
                }
                keywordTokens.any { isFuzzyMatch(qToken, it) } -> {
                    directScore += 80
                    tokenMatched = true
                }
            }

            // Subtitle match
            when {
                qToken in subtitleTokens || qStem in subtitleStems -> {
                    descriptionScore += 95
                    tokenMatched = true
                }
                subtitleTokens.any { it.startsWith(qToken) && qToken.length >= 3 } -> {
                    descriptionScore += 65
                    tokenMatched = true
                }
                subtitleTokens.any { isFuzzyMatch(qToken, it) } -> {
                    descriptionScore += 45
                    tokenMatched = true
                }
            }

            // Breadcrumb match
            if (qToken in breadcrumbTokens || breadcrumbTokens.any { it.startsWith(qToken) && qToken.length >= 3 }) {
                directScore += 45
                tokenMatched = true
            }

            if (tokenMatched) {
                matchedMeaningfulCount++
            }
        }

        // 4. Offline concept-graph matching (for describing features with different words!)
        val itemConcepts = item.concepts
        val matchedConcepts = if (queryConcepts.isNotEmpty() && itemConcepts.isNotEmpty()) {
            queryConcepts.intersect(itemConcepts)
        } else {
            emptySet()
        }

        if (matchedConcepts.isNotEmpty()) {
            // Single concept hit gives a moderate boost; multiple distinct concept hits
            // give a strong synergy bonus because they pinpoint the exact described feature.
            descriptionScore += matchedConcepts.size * 115
            if (matchedConcepts.size >= 2) {
                descriptionScore += (matchedConcepts.size - 1) * 140
            }
            // If user wrote a descriptive query that matched concepts well, surface the top intent hint
            if (bestIntentText == null && item.intents.isNotEmpty()) {
                bestIntentText = item.intents.first()
            }
        }

        // 5. Multi-word coverage bonus/penalty
        val totalTokens = meaningfulTokens.size.coerceAtLeast(1)
        val conceptCoverage = if (queryConcepts.isNotEmpty()) {
            matchedConcepts.size.toFloat() / queryConcepts.size.toFloat()
        } else 0f
        val tokenCoverage = matchedMeaningfulCount.toFloat() / totalTokens.toFloat()
        val combinedCoverage = maxOf(tokenCoverage, conceptCoverage)

        var totalScore = directScore + descriptionScore
        if (totalTokens >= 2) {
            if (matchedMeaningfulCount == totalTokens) {
                totalScore += 220
            } else if (combinedCoverage >= 0.66f) {
                totalScore += 110
            }
        }

        // Reject weak incidental matches
        val minThreshold = when {
            cleanedQuery.length <= 2 -> 150
            rawTokens.size == 1 -> 80
            else -> 130
        }
        if (totalScore < minThreshold) return null

        // For multi-word queries, require either a strong direct match, decent token coverage,
        // or strong concept match so single incidental stop/generic tokens don't flood results.
        if (totalTokens >= 2 && directScore < 200 && combinedCoverage < 0.34f && matchedConcepts.isEmpty()) {
            return null
        }

        val isDescriptiveQuery = rawTokens.size >= 3 || (directScore < 180 && descriptionScore > directScore)
        val matchedByDescription = isDescriptiveQuery && descriptionScore > directScore && bestIntentText != null

        return SearchResult(
            item = item,
            score = totalScore,
            matchedByDescription = matchedByDescription,
            matchedIntentHint = if (matchedByDescription) bestIntentText else null
        )
    }

    internal fun extractConcepts(tokens: List<String>): Set<String> {
        val out = LinkedHashSet<String>()
        for (token in tokens) {
            wordToConcepts[token]?.let { out.addAll(it) }
            val stemmed = stem(token)
            wordToConcepts[stemmed]?.let { out.addAll(it) }
        }
        return out
    }

    internal fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        val stripped = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return stripped
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun tokenize(normalized: String): List<String> {
        if (normalized.isBlank()) return emptyList()
        return normalized.split(' ').filter { it.isNotEmpty() }
    }

    internal fun stem(word: String): String {
        if (word.length <= 3) return word
        var w = word

        // Common Indonesian prefixes (only strip if stem stays meaningful)
        val idPrefixes = listOf("meng", "meny", "mem", "men", "ber", "ter", "di", "pe")
        for (prefix in idPrefixes) {
            if (w.startsWith(prefix) && w.length - prefix.length >= 4) {
                val candidate = w.removePrefix(prefix)
                if (candidate in rawLexiconWords) return candidate
            }
        }

        // Common Indonesian suffixes
        val idSuffixes = listOf("kan", "nya", "an")
        for (suffix in idSuffixes) {
            if (w.endsWith(suffix) && w.length - suffix.length >= 4) {
                val candidate = w.removeSuffix(suffix)
                if (candidate in rawLexiconWords) return candidate
            }
        }

        // Common English inflectional suffixes
        w = when {
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("ing") && w.length > 5 -> {
                val base = w.dropLast(3)
                if (base.length >= 2 && base.last() == base[base.length - 2]) base.dropLast(1) else base
            }
            w.endsWith("ed") && w.length > 4 -> {
                val base = w.dropLast(2)
                if (base.length >= 2 && base.last() == base[base.length - 2]) base.dropLast(1) else base
            }
            w.endsWith("es") && w.length > 4 -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 3 -> w.dropLast(1)
            else -> w
        }
        return w
    }

    internal fun isFuzzyMatch(queryToken: String, targetToken: String): Boolean {
        val qLen = queryToken.length
        val tLen = targetToken.length
        if (qLen < 4 || tLen < 4) return false
        val maxDist = if (qLen >= 7) 2 else 1
        if (kotlin.math.abs(qLen - tLen) > maxDist) return false
        // Require same starting character for short fuzzy matches to cut false positives
        if (qLen < 6 && queryToken[0] != targetToken[0]) return false
        return levenshteinDistance(queryToken, targetToken, maxDist) <= maxDist
    }

    internal fun levenshteinDistance(a: String, b: String, maxLimit: Int = Int.MAX_VALUE): Int {
        val m = a.length
        val n = b.length
        if (kotlin.math.abs(m - n) > maxLimit) return maxLimit + 1
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            var rowMin = curr[0]
            val ai = a[i - 1]
            for (j in 1..n) {
                val cost = if (ai == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxLimit) return maxLimit + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }
}
