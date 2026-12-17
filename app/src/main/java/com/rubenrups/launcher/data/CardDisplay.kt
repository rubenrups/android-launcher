package com.rubenrups.launcher.data

/**
 * The "Card display" options every car-mode card shares: whether its title row shows, and whether the card collapses
 * when it has nothing to show. Stored per profile in [CarLayout]; a card added later gets both without any code of its
 * own because the settings section is generated from [DashboardModules.all] and the card draws its title through
 * `CardTitle`.
 */
object CardDisplay {
    /**
     * Cards that have an empty state this option can act on, with whether they already collapse when empty today.
     * The other cards are never empty (clock, volume, quick settings, stats, glucose) or are switched on and off by
     * their own setting (weather, recents, parked car, speedometer, road warning), so they are not listed.
     */
    private val emptyDefaults: Map<String, Boolean> = mapOf(
        DashboardModules.NOTIFICATIONS to true,
        DashboardModules.MEDIA to false,
        DashboardModules.AGENDA to false,
        DashboardModules.NAVIGATION to false,
        DashboardModules.APPS to false,
        DashboardModules.CALLS to false,
    )

    fun hasEmptyState(key: String): Boolean = key in emptyDefaults

    fun hideWhenEmptyDefault(key: String): Boolean = emptyDefaults[key] ?: false

    fun titleShown(key: String, titleHidden: Set<String>): Boolean = key !in titleHidden

    /** The effective "Hide card when empty": the card's default, flipped when the user changed it. */
    fun hideWhenEmpty(key: String, flipped: Set<String>): Boolean = hideWhenEmptyDefault(key) != (key in flipped)

    /** [flipped] after setting [key]'s option to [hide]; only differences from the default are kept. */
    fun withHideWhenEmpty(key: String, hide: Boolean, flipped: Set<String>): Set<String> =
        if (hide != hideWhenEmptyDefault(key)) flipped + key else flipped - key

    /** True when the card should take no space at all. */
    fun collapses(key: String, isEmpty: Boolean, flipped: Set<String>): Boolean =
        isEmpty && hasEmptyState(key) && hideWhenEmpty(key, flipped)
}
