package ch.cluf.armarium.core

import ch.cluf.armarium.data.model.CompartmentKind

/**
 * Localized names used when the app creates default structure. Implemented by
 * the app layer (Android string resources); the core stays free of Android
 * dependencies so unit tests can provide a fake.
 */
interface DefaultLabels {
    /** FR « Ma garde-robe », EN « My wardrobe ». */
    val defaultWardrobeName: String

    /**
     * Default compartment name for [kind]; [indexOneBased] starts at 1.
     * FR: « Penderie », « Étagère 1 », « Tiroir 1 », « Boîte 1 », « Zone 1 ».
     * EN: « Hanging », « Shelf 1 », « Drawer 1 », « Box 1 », « Area 1 ».
     */
    fun compartmentName(kind: CompartmentKind, indexOneBased: Int): String
}
