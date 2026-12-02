package com.jannahos.siraj.notes

/**
 * The 114 surahs with transliterated and Arabic names and ayah counts.
 * Generated from the bundled Tanzil text (quran_merged.json / quran_uthmani.json);
 * counts sum to 6236.
 */
data class Surah(val number: Int, val name: String, val arabicName: String, val ayahCount: Int)

object SurahCatalog {
    val all: List<Surah> = listOf(
        Surah(1, "Al-Fatihah", "الفاتحة", 7),
        Surah(2, "Al-Baqarah", "البقرة", 286),
        Surah(3, "Ali 'Imran", "آل عمران", 200),
        Surah(4, "An-Nisa", "النساء", 176),
        Surah(5, "Al-Ma'idah", "المائدة", 120),
        Surah(6, "Al-An'am", "الأنعام", 165),
        Surah(7, "Al-A'raf", "الأعراف", 206),
        Surah(8, "Al-Anfal", "الأنفال", 75),
        Surah(9, "At-Tawbah", "التوبة", 129),
        Surah(10, "Yunus", "يونس", 109),
        Surah(11, "Hud", "هود", 123),
        Surah(12, "Yusuf", "يوسف", 111),
        Surah(13, "Ar-Ra'd", "الرعد", 43),
        Surah(14, "Ibrahim", "إبراهيم", 52),
        Surah(15, "Al-Hijr", "الحجر", 99),
        Surah(16, "An-Nahl", "النحل", 128),
        Surah(17, "Al-Isra", "الإسراء", 111),
        Surah(18, "Al-Kahf", "الكهف", 110),
        Surah(19, "Maryam", "مريم", 98),
        Surah(20, "Ta-Ha", "طه", 135),
        Surah(21, "Al-Anbiya", "الأنبياء", 112),
        Surah(22, "Al-Hajj", "الحج", 78),
        Surah(23, "Al-Mu'minun", "المؤمنون", 118),
        Surah(24, "An-Nur", "النور", 64),
        Surah(25, "Al-Furqan", "الفرقان", 77),
        Surah(26, "Ash-Shu'ara", "الشعراء", 227),
        Surah(27, "An-Naml", "النمل", 93),
        Surah(28, "Al-Qasas", "القصص", 88),
        Surah(29, "Al-'Ankabut", "العنكبوت", 69),
        Surah(30, "Ar-Rum", "الروم", 60),
        Surah(31, "Luqman", "لقمان", 34),
        Surah(32, "As-Sajdah", "السجدة", 30),
        Surah(33, "Al-Ahzab", "الأحزاب", 73),
        Surah(34, "Saba", "سبأ", 54),
        Surah(35, "Fatir", "فاطر", 45),
        Surah(36, "Ya-Sin", "يس", 83),
        Surah(37, "As-Saffat", "الصافات", 182),
        Surah(38, "Sad", "ص", 88),
        Surah(39, "Az-Zumar", "الزمر", 75),
        Surah(40, "Ghafir", "غافر", 85),
        Surah(41, "Fussilat", "فصلت", 54),
        Surah(42, "Ash-Shura", "الشورى", 53),
        Surah(43, "Az-Zukhruf", "الزخرف", 89),
        Surah(44, "Ad-Dukhan", "الدخان", 59),
        Surah(45, "Al-Jathiyah", "الجاثية", 37),
        Surah(46, "Al-Ahqaf", "الأحقاف", 35),
        Surah(47, "Muhammad", "محمد", 38),
        Surah(48, "Al-Fath", "الفتح", 29),
        Surah(49, "Al-Hujurat", "الحجرات", 18),
        Surah(50, "Qaf", "ق", 45),
        Surah(51, "Adh-Dhariyat", "الذاريات", 60),
        Surah(52, "At-Tur", "الطور", 49),
        Surah(53, "An-Najm", "النجم", 62),
        Surah(54, "Al-Qamar", "القمر", 55),
        Surah(55, "Ar-Rahman", "الرحمن", 78),
        Surah(56, "Al-Waqi'ah", "الواقعة", 96),
        Surah(57, "Al-Hadid", "الحديد", 29),
        Surah(58, "Al-Mujadilah", "المجادلة", 22),
        Surah(59, "Al-Hashr", "الحشر", 24),
        Surah(60, "Al-Mumtahanah", "الممتحنة", 13),
        Surah(61, "As-Saff", "الصف", 14),
        Surah(62, "Al-Jumu'ah", "الجمعة", 11),
        Surah(63, "Al-Munafiqun", "المنافقون", 11),
        Surah(64, "At-Taghabun", "التغابن", 18),
        Surah(65, "At-Talaq", "الطلاق", 12),
        Surah(66, "At-Tahrim", "التحريم", 12),
        Surah(67, "Al-Mulk", "الملك", 30),
        Surah(68, "Al-Qalam", "القلم", 52),
        Surah(69, "Al-Haqqah", "الحاقة", 52),
        Surah(70, "Al-Ma'arij", "المعارج", 44),
        Surah(71, "Nuh", "نوح", 28),
        Surah(72, "Al-Jinn", "الجن", 28),
        Surah(73, "Al-Muzzammil", "المزمل", 20),
        Surah(74, "Al-Muddaththir", "المدثر", 56),
        Surah(75, "Al-Qiyamah", "القيامة", 40),
        Surah(76, "Al-Insan", "الإنسان", 31),
        Surah(77, "Al-Mursalat", "المرسلات", 50),
        Surah(78, "An-Naba", "النبأ", 40),
        Surah(79, "An-Nazi'at", "النازعات", 46),
        Surah(80, "'Abasa", "عبس", 42),
        Surah(81, "At-Takwir", "التكوير", 29),
        Surah(82, "Al-Infitar", "الانفطار", 19),
        Surah(83, "Al-Mutaffifin", "المطففين", 36),
        Surah(84, "Al-Inshiqaq", "الانشقاق", 25),
        Surah(85, "Al-Buruj", "البروج", 22),
        Surah(86, "At-Tariq", "الطارق", 17),
        Surah(87, "Al-A'la", "الأعلى", 19),
        Surah(88, "Al-Ghashiyah", "الغاشية", 26),
        Surah(89, "Al-Fajr", "الفجر", 30),
        Surah(90, "Al-Balad", "البلد", 20),
        Surah(91, "Ash-Shams", "الشمس", 15),
        Surah(92, "Al-Layl", "الليل", 21),
        Surah(93, "Ad-Duha", "الضحى", 11),
        Surah(94, "Ash-Sharh", "الشرح", 8),
        Surah(95, "At-Tin", "التين", 8),
        Surah(96, "Al-'Alaq", "العلق", 19),
        Surah(97, "Al-Qadr", "القدر", 5),
        Surah(98, "Al-Bayyinah", "البينة", 8),
        Surah(99, "Az-Zalzalah", "الزلزلة", 8),
        Surah(100, "Al-'Adiyat", "العاديات", 11),
        Surah(101, "Al-Qari'ah", "القارعة", 11),
        Surah(102, "At-Takathur", "التكاثر", 8),
        Surah(103, "Al-'Asr", "العصر", 3),
        Surah(104, "Al-Humazah", "الهمزة", 9),
        Surah(105, "Al-Fil", "الفيل", 5),
        Surah(106, "Quraysh", "قريش", 4),
        Surah(107, "Al-Ma'un", "الماعون", 7),
        Surah(108, "Al-Kawthar", "الكوثر", 3),
        Surah(109, "Al-Kafirun", "الكافرون", 6),
        Surah(110, "An-Nasr", "النصر", 3),
        Surah(111, "Al-Masad", "المسد", 5),
        Surah(112, "Al-Ikhlas", "الإخلاص", 4),
        Surah(113, "Al-Falaq", "الفلق", 5),
        Surah(114, "An-Nas", "الناس", 6),
    )

    fun byNumber(n: Int): Surah? = all.getOrNull(n - 1)

    private fun key(s: String) = s.lowercase()
        .replace(Regex("^(al|an|ar|as|at|ad|adh|az|ash|aal)[- ']"), "")
        .filter { it.isLetterOrDigit() }

    private val byKey: Map<String, Surah> by lazy {
        val m = HashMap<String, Surah>()
        all.forEach { s -> m[key(s.name)] = s }
        // Common alternative spellings.
        mapOf(
            "fatiha" to 1, "fatihah" to 1, "baqara" to 2, "imran" to 3, "aliimran" to 3, "nisa" to 4,
            "maida" to 5, "maidah" to 5, "anam" to 6, "araf" to 7, "anfal" to 8, "tawba" to 9, "tawbah" to 9,
            "yunus" to 10, "hud" to 11, "yusuf" to 12, "rad" to 13, "ibrahim" to 14, "hijr" to 15, "nahl" to 16,
            "isra" to 17, "kahf" to 18, "maryam" to 19, "taha" to 20, "anbiya" to 21, "hajj" to 22,
            "muminun" to 23, "nur" to 24, "furqan" to 25, "shuara" to 26, "naml" to 27, "qasas" to 28,
            "ankabut" to 29, "rum" to 30, "luqman" to 31, "sajda" to 32, "sajdah" to 32, "ahzab" to 33,
            "saba" to 34, "fatir" to 35, "yasin" to 36, "yaseen" to 36, "saffat" to 37, "sad" to 38, "zumar" to 39,
            "ghafir" to 40, "fussilat" to 41, "shura" to 42, "zukhruf" to 43, "dukhan" to 44, "jathiya" to 45,
            "ahqaf" to 46, "muhammad" to 47, "fath" to 48, "hujurat" to 49, "qaf" to 50, "dhariyat" to 51,
            "tur" to 52, "najm" to 53, "qamar" to 54, "rahman" to 55, "waqia" to 56, "waqiah" to 56,
            "hadid" to 57, "mujadila" to 58, "hashr" to 59, "mumtahana" to 60, "saff" to 61, "jumua" to 62,
            "jumuah" to 62, "munafiqun" to 63, "taghabun" to 64, "talaq" to 65, "tahrim" to 66, "mulk" to 67,
            "qalam" to 68, "haqqa" to 69, "maarij" to 70, "nuh" to 71, "jinn" to 72, "muzzammil" to 73,
            "muddaththir" to 74, "qiyama" to 75, "qiyamah" to 75, "insan" to 76, "mursalat" to 77, "naba" to 78,
            "naziat" to 79, "abasa" to 80, "takwir" to 81, "infitar" to 82, "mutaffifin" to 83, "inshiqaq" to 84,
            "buruj" to 85, "tariq" to 86, "ala" to 87, "ghashiya" to 88, "fajr" to 89, "balad" to 90,
            "shams" to 91, "layl" to 92, "duha" to 93, "sharh" to 94, "inshirah" to 94, "tin" to 95, "alaq" to 96,
            "qadr" to 97, "bayyina" to 98, "zalzala" to 99, "zalzalah" to 99, "adiyat" to 100, "qaria" to 101,
            "takathur" to 102, "asr" to 103, "humaza" to 104, "fil" to 105, "quraysh" to 106, "quraish" to 106,
            "maun" to 107, "kawthar" to 108, "kafirun" to 109, "nasr" to 110, "masad" to 111, "lahab" to 111,
            "ikhlas" to 112, "falaq" to 113, "nas" to 114
        ).forEach { (k, n) -> m.putIfAbsent(k, all[n - 1]) }
        m
    }

    /** Resolves "al-baqarah", "Baqara", "yaseen", "2" etc. */
    fun find(query: String): Surah? {
        val q = query.trim()
        q.toIntOrNull()?.let { return byNumber(it) }
        return byKey[key(q)] ?: byKey[q.lowercase().filter { it.isLetterOrDigit() }]
    }
}
