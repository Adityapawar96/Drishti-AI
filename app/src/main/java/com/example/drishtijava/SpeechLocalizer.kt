package com.example.drishtijava

import java.util.Locale

/** Builds short spoken alerts in the selected language without requiring network access. */
class SpeechLocalizer(language: SpeechLanguage?) {

    enum class Location { LEFT, CENTER, RIGHT, VIEW }

    class NamedPerson(rawName: String?, rawLocation: Location?) {
        @JvmField
        val name: String = rawName?.trim().orEmpty()

        @JvmField
        val location: Location = rawLocation ?: Location.VIEW

        override fun equals(other: Any?): Boolean =
            other is NamedPerson && name == other.name && location == other.location

        override fun hashCode(): Int = 31 * name.hashCode() + location.hashCode()

        override fun toString(): String = "NamedPerson(name=$name, location=$location)"
    }

    private val language: SpeechLanguage = language ?: SpeechLanguage.ENGLISH

    fun objectAlert(
        label: String?,
        count: Int,
        possible: Boolean,
        location: Location?
    ): String {
        val safeLabel = label?.trim().orEmpty().ifEmpty { "object" }
        val safeLocation = location ?: Location.VIEW
        val localizedLabel = localizeLabel(safeLabel)
        val safeCount = count.coerceAtLeast(1)

        return when (language) {
            SpeechLanguage.ENGLISH -> buildString {
                if (possible) append("Possible ")
                if (safeCount == 1) {
                    append(safeLabel).append(", ").append(englishLocation(safeLocation))
                } else {
                    append(safeCount).append(' ').append(pluralize(safeLabel, safeCount))
                        .append(" in the camera view")
                    if (safeLocation != Location.VIEW) {
                        append(", mostly ").append(shortEnglishLocation(safeLocation))
                    }
                }
                append('.')
            }

            SpeechLanguage.HINDI -> if (safeCount == 1) {
                "${if (possible) "संभावित " else ""}$localizedLabel, ${hindiLocation(safeLocation)}।"
            } else {
                "${if (possible) "संभावित " else ""}कैमरे के दृश्य में $safeCount $localizedLabel हैं${localizedQualifier(safeLocation, hindi = true)}।"
            }

            SpeechLanguage.MARATHI -> if (safeCount == 1) {
                "${if (possible) "संभाव्य " else ""}$localizedLabel, ${marathiLocation(safeLocation)}."
            } else {
                "${if (possible) "संभाव्य " else ""}कॅमेरा दृश्यात $safeCount $localizedLabel आहेत${localizedQualifier(safeLocation, hindi = false)}."
            }
        }
    }

    fun personAlert(count: Int, possible: Boolean, location: Location?): String {
        val safeCount = count.coerceAtLeast(1)
        val safeLocation = location ?: Location.VIEW
        return when (language) {
            SpeechLanguage.ENGLISH -> if (safeCount > 1) {
                "$safeCount people in the camera view."
            } else {
                "${if (possible) "Possible person" else "Person"}, ${englishLocation(safeLocation)}."
            }

            SpeechLanguage.HINDI -> if (safeCount > 1) {
                "कैमरे के दृश्य में $safeCount लोग।"
            } else {
                "${if (possible) "संभावित व्यक्ति" else "व्यक्ति"}, ${hindiLocation(safeLocation)}।"
            }

            SpeechLanguage.MARATHI -> if (safeCount > 1) {
                "कॅमेरा दृश्यात $safeCount लोक आहेत."
            } else {
                "${if (possible) "संभाव्य व्यक्ती" else "व्यक्ती"}, ${marathiLocation(safeLocation)}."
            }
        }
    }

    fun knownPersonAlerts(people: Iterable<NamedPerson>?): String {
        if (people == null) return ""
        return buildString {
            for (person in people) {
                val cleanName = person.name.trim()
                if (cleanName.isEmpty()) continue
                if (isNotEmpty()) append(' ')
                append(cleanName).append(", ")
                when (language) {
                    SpeechLanguage.ENGLISH -> append(englishLocation(person.location)).append('.')
                    SpeechLanguage.HINDI -> append(hindiLocation(person.location)).append('।')
                    SpeechLanguage.MARATHI -> append(marathiLocation(person.location)).append('.')
                }
            }
        }
    }

    fun localizeLabel(label: String?): String {
        if (label == null) return ""
        val normalized = label.trim().lowercase(Locale.ROOT)
        if (normalized == "pothole") {
            return when (language) {
                SpeechLanguage.HINDI -> "सड़क का गड्ढा"
                SpeechLanguage.MARATHI -> "रस्त्यातील खड्डा"
                SpeechLanguage.ENGLISH -> label
            }
        }
        return when (language) {
            SpeechLanguage.HINDI -> HINDI_LABELS[normalized] ?: label
            SpeechLanguage.MARATHI -> MARATHI_LABELS[normalized] ?: label
            SpeechLanguage.ENGLISH -> label
        }
    }

    private fun localizedQualifier(location: Location, hindi: Boolean): String {
        if (location == Location.VIEW) return ""
        val direction = if (hindi) hindiShortLocation(location) else marathiShortLocation(location)
        return if (hindi) ", मुख्य रूप से $direction" else ", प्रामुख्याने $direction"
    }

    companion object {
        private val COCO_LABELS = arrayOf(
            "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck",
            "boat", "traffic light", "fire hydrant", "stop sign", "parking meter", "bench",
            "bird", "cat", "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra",
            "giraffe", "backpack", "umbrella", "handbag", "tie", "suitcase", "frisbee",
            "skis", "snowboard", "sports ball", "kite", "baseball bat", "baseball glove",
            "skateboard", "surfboard", "tennis racket", "bottle", "wine glass", "cup", "fork",
            "knife", "spoon", "bowl", "banana", "apple", "sandwich", "orange", "broccoli",
            "carrot", "hot dog", "pizza", "donut", "cake", "chair", "couch", "potted plant",
            "bed", "dining table", "toilet", "tv", "laptop", "mouse", "remote", "keyboard",
            "cell phone", "microwave", "oven", "toaster", "sink", "refrigerator", "book",
            "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush"
        )

        private val HINDI_LABELS = translations(
            "व्यक्ति", "साइकिल", "कार", "मोटरसाइकिल", "हवाई जहाज़", "बस", "रेलगाड़ी", "ट्रक",
            "नाव", "ट्रैफिक लाइट", "अग्निशामक नल", "स्टॉप साइन", "पार्किंग मीटर", "बेंच",
            "पक्षी", "बिल्ली", "कुत्ता", "घोड़ा", "भेड़", "गाय", "हाथी", "भालू", "ज़ेब्रा",
            "जिराफ़", "बैग", "छाता", "हैंडबैग", "टाई", "सूटकेस", "फ्रिस्बी", "स्की", "स्नोबोर्ड",
            "गेंद", "पतंग", "बेसबॉल बैट", "बेसबॉल दस्ताना", "स्केटबोर्ड", "सर्फ़बोर्ड",
            "टेनिस रैकेट", "बोतल", "गिलास", "कप", "कांटा", "चाकू", "चम्मच", "कटोरा", "केला",
            "सेब", "सैंडविच", "संतरा", "ब्रोकोली", "गाजर", "हॉट डॉग", "पिज़्ज़ा", "डोनट", "केक",
            "कुर्सी", "सोफ़ा", "गमले का पौधा", "बिस्तर", "खाने की मेज़", "शौचालय", "टीवी",
            "लैपटॉप", "माउस", "रिमोट", "कीबोर्ड", "मोबाइल फ़ोन", "माइक्रोवेव", "ओवन", "टोस्टर",
            "सिंक", "फ्रिज", "किताब", "घड़ी", "फूलदान", "कैंची", "टेडी बियर", "हेयर ड्रायर",
            "टूथब्रश"
        )

        private val MARATHI_LABELS = translations(
            "व्यक्ती", "सायकल", "कार", "मोटारसायकल", "विमान", "बस", "आगगाडी", "ट्रक",
            "नाव", "वाहतूक दिवा", "अग्निशामक नळ", "थांबा चिन्ह", "पार्किंग मीटर", "बाक",
            "पक्षी", "मांजर", "कुत्रा", "घोडा", "मेंढी", "गाय", "हत्ती", "अस्वल", "झेब्रा",
            "जिराफ", "पिशवी", "छत्री", "हँडबॅग", "टाय", "सूटकेस", "फ्रिस्बी", "स्की", "स्नोबोर्ड",
            "चेंडू", "पतंग", "बेसबॉल बॅट", "बेसबॉल ग्लोव्ह", "स्केटबोर्ड", "सर्फबोर्ड",
            "टेनिस रॅकेट", "बाटली", "ग्लास", "कप", "काटा", "सुरी", "चमचा", "वाडगा", "केळे",
            "सफरचंद", "सँडविच", "संत्रे", "ब्रोकोली", "गाजर", "हॉट डॉग", "पिझ्झा", "डोनट", "केक",
            "खुर्ची", "सोफा", "कुंडीतील रोप", "अंथरूण", "जेवणाचे टेबल", "शौचालय", "टीव्ही",
            "लॅपटॉप", "माऊस", "रिमोट", "कीबोर्ड", "मोबाइल फोन", "मायक्रोवेव्ह", "ओव्हन", "टोस्टर",
            "सिंक", "फ्रिज", "पुस्तक", "घड्याळ", "फुलदाणी", "कात्री", "टेडी बेअर", "हेअर ड्रायर",
            "टूथब्रश"
        )

        private fun englishLocation(location: Location): String = when (location) {
            Location.LEFT -> "on the left side of the view"
            Location.CENTER -> "in the center of the view"
            Location.RIGHT -> "on the right side of the view"
            Location.VIEW -> "in the camera view"
        }

        private fun shortEnglishLocation(location: Location): String = when (location) {
            Location.LEFT -> "on the left"
            Location.CENTER -> "in the center"
            Location.RIGHT -> "on the right"
            Location.VIEW -> "in the camera view"
        }

        private fun hindiLocation(location: Location): String = when (location) {
            Location.LEFT -> "दृश्य के बाईं ओर"
            Location.CENTER -> "दृश्य के बीच में"
            Location.RIGHT -> "दृश्य के दाईं ओर"
            Location.VIEW -> "कैमरे के दृश्य में"
        }

        private fun marathiLocation(location: Location): String = when (location) {
            Location.LEFT -> "दृश्याच्या डाव्या बाजूला"
            Location.CENTER -> "दृश्याच्या मध्यभागी"
            Location.RIGHT -> "दृश्याच्या उजव्या बाजूला"
            Location.VIEW -> "कॅमेरा दृश्यात"
        }

        private fun hindiShortLocation(location: Location): String = when (location) {
            Location.LEFT -> "बाईं ओर"
            Location.CENTER -> "बीच में"
            Location.RIGHT -> "दाईं ओर"
            Location.VIEW -> "कैमरे के दृश्य में"
        }

        private fun marathiShortLocation(location: Location): String = when (location) {
            Location.LEFT -> "डाव्या बाजूला"
            Location.CENTER -> "मध्यभागी"
            Location.RIGHT -> "उजव्या बाजूला"
            Location.VIEW -> "कॅमेरा दृश्यात"
        }

        private fun pluralize(label: String, count: Int): String {
            if (count == 1) return label
            val lower = label.lowercase(Locale.ROOT)
            return when (lower) {
                "person" -> "people"
                "mouse" -> "mice"
                "knife" -> "knives"
                "sheep", "scissors" -> label
                "tv" -> "TVs"
                else -> when {
                    lower.endsWith("ch") || lower.endsWith("sh") || lower.endsWith("s") ||
                        lower.endsWith("x") || lower.endsWith("z") -> "${label}es"
                    lower.endsWith("y") && lower.length > 1 &&
                        lower[lower.length - 2] !in "aeiou" -> "${label.dropLast(1)}ies"
                    else -> "${label}s"
                }
            }
        }

        private fun translations(vararg labels: String): Map<String, String> {
            check(labels.size == COCO_LABELS.size) { "Every COCO class needs a translation" }
            return COCO_LABELS.indices.associate { index -> COCO_LABELS[index] to labels[index] }
        }
    }
}
