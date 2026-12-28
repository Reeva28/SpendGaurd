package com.spendguard.data

/**
 * An app SpendGuard watches (by package name, via Usage Access).
 *
 * [packageName] is the key everything is stored under. [aliases] are other package names that count
 * as the same app. [labelMatch], if set, also matches any installed app whose display name contains
 * that word: a safety net for apps whose exact package name could not be confirmed.
 */
data class TrackedApp(
    val packageName: String,
    val name: String,
    val color: Long,
    val aliases: Set<String> = emptySet(),
    val labelMatch: String? = null,
    /** Food delivery app: gets the 5-minute pause before ordering. */
    val food: Boolean = false,
)

object AppCatalog {
    val apps: List<TrackedApp> = listOf(
        // Food
        TrackedApp("in.swiggy.android", "Swiggy", 0xFFFC8019, food = true),
        TrackedApp("com.application.zomato", "Zomato", 0xFFE23744, food = true),
        TrackedApp("in.swiggy.android.toing", "Toing", 0xFF8E44EC, labelMatch = "toing", food = true),
        TrackedApp("com.done.faasos", "EatSure", 0xFF00A86B, labelMatch = "eatsure", food = true),
        // Shopping
        TrackedApp("in.amazon.mShop.android.shopping", "Amazon", 0xFF232F3E),
        TrackedApp("com.flipkart.android", "Flipkart", 0xFF2874F0),
        TrackedApp("com.myntra.android", "Myntra", 0xFFFF3F6C),
        TrackedApp("com.meesho.supply", "Meesho", 0xFF9F2089),
        TrackedApp("com.fsn.nykaa", "Nykaa", 0xFFFC2779, labelMatch = "nykaa"),
    )

    /** Canonical package names (the storage keys). */
    val packages: Set<String> = apps.map { it.packageName }.toSet()

    private val byPackage: Map<String, TrackedApp> =
        apps.flatMap { app -> (app.aliases + app.packageName).map { it to app } }.toMap()

    fun find(packageName: String): TrackedApp? = byPackage[packageName]

    fun isFood(packageName: String): Boolean = find(packageName)?.food == true

    fun name(packageName: String): String = find(packageName)?.name ?: packageName

    /**
     * Which tracked app (canonical package) a foreground package belongs to, or null if none.
     * [label] is the installed app's display name; it is only used for apps that set [TrackedApp.labelMatch].
     */
    fun resolve(packageName: String, label: String?): String? {
        find(packageName)?.let { return it.packageName }
        val l = label?.lowercase() ?: return null
        return apps.firstOrNull { app -> app.labelMatch?.let { l.contains(it) } == true }?.packageName
    }
}
