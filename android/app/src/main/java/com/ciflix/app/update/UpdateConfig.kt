package com.ciflix.app.update

object UpdateConfig {
    /**
     * الرابط المركزي الوحيد لملف update.json الخاص بالتحديثات.
     * عند تجهيز مستودع GitHub Releases العام لاحقاً، ضع رابط الملف العام هنا فقط
     * دون الحاجة إلى تعديل أي جزء آخر من التطبيق.
     */
    const val UPDATE_MANIFEST_URL: String =
        "https://raw.githubusercontent.com/mustafavip98-boop/Cflix/main/update.json"

    const val UPDATES_DIRECTORY_NAME = "ciflix_updates"
    const val UPDATE_APK_FILE_NAME = "CifliX-update.apk"
    const val UPDATE_APK_STAGING_NAME = "CifliX-update.staging.apk"
    const val UPDATE_APK_PART_NAME = "CifliX-update.apk.part"
}
