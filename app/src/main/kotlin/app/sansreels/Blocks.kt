package app.sansreels

/** Ce que l'app sait bloquer, chacun activable à part. */
enum class Block { REELS, FOR_YOU, EXPLORE, SHORTS, TIKTOK, WEB }

/** Les blocages retenus. Pur, donc testable. Tout est bloqué tant que rien n'a été choisi. */
class Blocks(private val store: Store) {
    operator fun get(block: Block) = store.get(key(block)) == null
    operator fun set(block: Block, on: Boolean) = store.put(key(block), if (on) null else "1")

    val active get() = Block.entries.filterTo(mutableSetOf()) { this[it] }

    private fun key(block: Block) = "allow_${block.name.lowercase()}"
}
