package app.sansreels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAddressTest {
    @Test fun `les réels et les Shorts sont bloqués`() = listOf(
        "instagram.com/reels/", "https://www.instagram.com/reels/Cabc123/", "instagram.com/reel/Cabc?igsh=x",
        "www.instagram.com/un.compte/reels/", "instagram.com/un.compte/reel/Cabc/", "instagram.com/explore/", "m.youtube.com/shorts/abc-123",
        "https://m.youtube.com/shorts/abc?feature=share", "youtube.com/shorts", "\u200Em.youtube.com/shorts/abc\u200E",
    ).forEach { assertTrue(it, WebAddress.isBlocked(it)) }

    @Test fun `le reste du web est laissé tranquille`() = listOf(
        "", "instagram.com", "instagram.com/direct/inbox/", "instagram.com/p/Cabc/", "instagram.com/reelsfan/", "instagram.com/explore/search/",
        "youtube.com/watch?v=shorts", "m.youtube.com", "exemple.fr/instagram.com/reels/", "notinstagram.com/reels/",
        "google.com/search?q=youtube.com/shorts", "youtube shorts",
    ).forEach { assertFalse(it, WebAddress.isBlocked(it)) }
}
