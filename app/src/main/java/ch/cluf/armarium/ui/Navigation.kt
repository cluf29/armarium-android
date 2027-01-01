package ch.cluf.armarium.ui

enum class MainTab {
    INVENTORY,
    WARDROBES,
    STATS,
    SETTINGS,
}

sealed interface Dest {
    data class ItemDetail(val itemId: Long) : Dest
    data class ItemEdit(val itemId: Long? = null, val compartmentId: Long? = null) : Dest
}

class AppNav(
    val push: (Dest) -> Unit,
    val pop: () -> Unit,
    val switchTab: (MainTab) -> Unit,
    val showMessage: (String) -> Unit,
    val openUnplacedInventory: () -> Unit,
)
