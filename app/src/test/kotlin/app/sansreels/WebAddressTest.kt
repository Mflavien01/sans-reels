package app.sansreels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAddressTest {
    private val all = Block.entries.toSet()

    @Test fun `les réels et les Shorts sont bloqués`() = listOf(
        "instagram.com/reels/", "https://www.instagram.com/reels/Cabc123/", "instagram.com/reel/Cabc?igsh=x",
        "www.instagram.com/un.compte/reels/", "instagram.com/un.compte/reel/Cabc/", "instagram.com/explore/", "m.youtube.com/shorts/abc-123",
        "https://m.youtube.com/shorts/abc?feature=share", "youtube.com/shorts", "\u200Em.youtube.com/shorts/abc\u200E",
        "tiktok.com", "https://www.tiktok.com/", "tiktok.com/foryou?lang=fr", "www.tiktok.com/explore", "tiktok.com/discover/chat", "tiktok.com/fr/",
    ).forEach { assertTrue(it, WebAddress.isBlocked(it, all)) }

    @Test fun `le reste du web est laissé tranquille`() = listOf(
        "", "instagram.com", "instagram.com/direct/inbox/", "instagram.com/p/Cabc/", "instagram.com/reelsfan/", "instagram.com/explore/search/",
        "youtube.com/watch?v=shorts", "m.youtube.com", "exemple.fr/instagram.com/reels/", "notinstagram.com/reels/",
        "tiktok.com/messages?lang=fr", "tiktok.com/@ami", "tiktok.com/@ami/video/123", "tiktok.com/following", "tiktok.com/login", "google.com/search?q=youtube.com/shorts", "youtube shorts",
    ).forEach { assertFalse(it, WebAddress.isBlocked(it, all)) }

    @Test fun `seul ce qui est bloqué dans les apps l'est dans le navigateur`() {
        val pages = mapOf(
            Block.REELS to "instagram.com/reels/", Block.EXPLORE to "instagram.com/explore/",
            Block.SHORTS to "youtube.com/shorts/abc", Block.TIKTOK to "tiktok.com/foryou",
        )
        pages.forEach { (block, page) ->
            assertFalse(page, WebAddress.isBlocked(page, all - block))
            assertTrue(page, WebAddress.isBlocked(page, setOf(block, Block.WEB)))
            assertFalse(page, WebAddress.isBlocked(page, all - Block.WEB))
        }
    }
}
