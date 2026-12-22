package com.example.util

data class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val flag: String,
    val isRtl: Boolean = false
)

object SupportedLanguages {
    val all: List<AppLanguage> = listOf(
        AppLanguage("ar", "العربية (فصحى / عام)", "Arabic", "🇸🇦", isRtl = true),
        AppLanguage("ar-EG", "العربية (مصر)", "Egyptian Arabic", "🇪🇬", isRtl = true),
        AppLanguage("ar-SA", "العربية (السعودية)", "Saudi Arabic", "🇸🇦", isRtl = true),
        AppLanguage("ar-AE", "العربية (الإمارات)", "Gulf Arabic", "🇦🇪", isRtl = true),
        AppLanguage("ar-MA", "العربية (المغرب)", "Moroccan Arabic", "🇲🇦", isRtl = true),
        AppLanguage("en-US", "English (US)", "English (US)", "🇺🇸"),
        AppLanguage("en-GB", "English (UK)", "English (UK)", "🇬🇧"),
        AppLanguage("fr-FR", "Français", "French", "🇫🇷"),
        AppLanguage("es-ES", "Español", "Spanish", "🇪🇸"),
        AppLanguage("de-DE", "Deutsch", "German", "🇩🇪"),
        AppLanguage("tr-TR", "Türkçe", "Turkish", "🇹🇷"),
        AppLanguage("it-IT", "Italiano", "Italian", "🇮🇹"),
        AppLanguage("pt-BR", "Português", "Portuguese", "🇧🇷"),
        AppLanguage("ru-RU", "Русский", "Russian", "🇷🇺"),
        AppLanguage("zh-CN", "中文 (简体)", "Chinese", "🇨🇳"),
        AppLanguage("ja-JP", "日本語", "Japanese", "🇯🇵"),
        AppLanguage("ko-KR", "한국어", "Korean", "🇰🇷"),
        AppLanguage("hi-IN", "हिन्दी", "Hindi", "🇮🇳"),
        AppLanguage("ur-PK", "اردو", "Urdu", "🇵🇰", isRtl = true),
        AppLanguage("fa-IR", "فارسی", "Persian", "🇮🇷", isRtl = true),
        AppLanguage("id-ID", "Bahasa Indonesia", "Indonesian", "🇮🇩"),
        AppLanguage("nl-NL", "Nederlands", "Dutch", "🇳🇱"),
        AppLanguage("pl-PL", "Polski", "Polish", "🇵🇱"),
        AppLanguage("sv-SE", "Svenska", "Swedish", "🇸🇪"),
    )

    fun byCode(code: String): AppLanguage =
        all.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: all.firstOrNull { code.startsWith(it.code.substringBefore("-"), ignoreCase = true) }
            ?: all.first()

    fun isSameBaseLanguage(a: String, b: String): Boolean {
        val baseA = a.substringBefore("-").lowercase()
        val baseB = b.substringBefore("-").lowercase()
        return baseA == baseB
    }
}
