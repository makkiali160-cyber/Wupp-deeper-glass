package com.wa.beastclient.ui

import com.wa.beastclient.data.db.ChatEntity
import com.wa.beastclient.data.db.MessageEntity
import com.wa.beastclient.ui.components.mapPagerPositionToNavPosition
import com.wa.beastclient.ui.components.mediaChromeOpenGate
import com.wa.beastclient.ui.components.mediaZoomBackdropAlpha
import com.wa.beastclient.ui.components.resolveNavPillSurfaceAlpha
import com.wa.beastclient.ui.components.scrollEdgeFadeStops
import com.wa.beastclient.ui.screens.countsTowardUnreadDivider
import com.wa.beastclient.ui.screens.localUnreadDividerFrom
import com.wa.beastclient.ui.screens.resolveHomeChromePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Helpers behind the smoothness fixes: tab header/pill following a swipe, the unread badge and
 * chip agreeing, the unread line on the first frame, list edge fades and the photo viewer's
 * open/close choreography.
 */
class SmoothChromeHelpersTest {

    // --- Tab header and pill ---

    @Test
    fun headerFollowsWhereTheSwipeIsHeading() {
        assertEquals(2, resolveHomeChromePage(isScrollInProgress = true, currentPage = 1, targetPage = 2))
        assertEquals(1, resolveHomeChromePage(isScrollInProgress = false, currentPage = 1, targetPage = 2))
    }

    @Test
    fun pillPositionTracksThePagerBetweenTabs() {
        val order = listOf(0, 1, 5, 3)
        assertEquals(0f, mapPagerPositionToNavPosition(0f, order, order)!!, 0.0001f)
        assertEquals(1.5f, mapPagerPositionToNavPosition(1.5f, order, order)!!, 0.0001f)
        assertEquals(3f, mapPagerPositionToNavPosition(3f, order, order)!!, 0.0001f)
        // Overscroll past the ends stays on the end tabs.
        assertEquals(0f, mapPagerPositionToNavPosition(-0.3f, order, order)!!, 0.0001f)
        assertEquals(3f, mapPagerPositionToNavPosition(3.4f, order, order)!!, 0.0001f)
    }

    @Test
    fun pillMapsThroughTabIdsWhenOrdersDiffer() {
        val pager = listOf(0, 1, 5)
        val nav = listOf(5, 0, 1)
        // Halfway from Chats (nav slot 1) to Updates (nav slot 2).
        assertEquals(1.5f, mapPagerPositionToNavPosition(0.5f, pager, nav)!!, 0.0001f)
        // A page with no slot: no position rather than a wrong one.
        assertNull(mapPagerPositionToNavPosition(0.5f, listOf(0, 9), nav))
        assertNull(mapPagerPositionToNavPosition(0f, emptyList(), nav))
    }

    @Test
    fun navPillIsMoreSolidThanBeforeAndNearlyOpaqueWithoutBlur() {
        assertEquals(26f, com.wa.beastclient.ui.components.NAV_PILL_BLUR_DP, 0.001f)
        assertEquals(0.42f, com.wa.beastclient.ui.components.NAV_SCRIM_MID_ALPHA, 0.001f)
        assertEquals(0.78f, com.wa.beastclient.ui.components.NAV_SCRIM_LOW_ALPHA, 0.001f)
        assertEquals(0.90f, com.wa.beastclient.ui.components.NAV_SCRIM_EDGE_ALPHA, 0.001f)
        assertEquals(0.74f, resolveNavPillSurfaceAlpha(isDark = true, liveBlur = true), 0.001f)
        assertEquals(0.82f, resolveNavPillSurfaceAlpha(isDark = false, liveBlur = true), 0.001f)
        assertEquals(0.95f, resolveNavPillSurfaceAlpha(isDark = true, liveBlur = false), 0.001f)
        assertEquals(0.97f, resolveNavPillSurfaceAlpha(isDark = false, liveBlur = false), 0.001f)
    }

    // --- Unread badge and chip ---

    private val dm = ChatEntity(jid = "1@s.whatsapp.net", name = "A", unreadCount = 2, lastMessagePreview = "hi")
    private val dmRead = ChatEntity(jid = "2@s.whatsapp.net", name = "B", lastMessagePreview = "hi")
    private val group = ChatEntity(jid = "9@g.us", name = "G", isGroup = true, unreadCount = 39, lastMessagePreview = "x")
    private val lockedDm = ChatEntity(jid = "3@s.whatsapp.net", name = "L", isLocked = true, unreadCount = 1, lastMessagePreview = "s")
    private val broadcast = ChatEntity(jid = "123@broadcast", name = "List", unreadCount = 4, lastMessagePreview = "b")
    private val channel = ChatEntity(jid = "5@newsletter", name = "News", unreadCount = 7, lastMessagePreview = "n")
    private val community = ChatEntity(jid = "7@g.us", name = "Comm", isGroup = true, isCommunityParent = true, unreadCount = 3, lastMessagePreview = "c")
    private val all = listOf(dm, dmRead, group, lockedDm, broadcast, channel, community)

    @Test
    fun badgeCountIsExactlyTheUnreadList() {
        for (hideLocked in listOf(true, false)) {
            for (separate in listOf(true, false)) {
                for (communities in listOf(true, false)) {
                    val counts = computeHomeUnreadCounts(all, hideLocked, separate, communities)
                    val chatsList = filterHomeThreads(
                        all, HomeFilterChip.UNREAD, "", hideLocked,
                        groupFilter = if (separate) false else null,
                        includeCommunityParents = communities
                    )
                    assertEquals("chats hide=$hideLocked sep=$separate comm=$communities", chatsList.size, counts.chats)
                    if (separate) {
                        val groupsList = filterHomeThreads(
                            all, HomeFilterChip.UNREAD, "", hideLocked,
                            groupFilter = true,
                            includeCommunityParents = communities
                        )
                        assertEquals(groupsList.size, counts.groups)
                    } else {
                        assertEquals(0, counts.groups)
                    }
                }
            }
        }
    }

    @Test
    fun badgeSkipsBroadcastListsAndChannels() {
        val counts = computeHomeUnreadCounts(all, hideLocked = true, separateGroupsAndChats = false, includeCommunityParents = false)
        // dm + group only: no broadcast list, channel, locked chat or community.
        assertEquals(2, counts.chats)
        val withCommunities = computeHomeUnreadCounts(all, hideLocked = true, separateGroupsAndChats = false, includeCommunityParents = true)
        assertEquals(3, withCommunities.chats)
    }

    // --- Unread line on the first frame ---

    private fun msg(id: String, fromMe: Boolean = false, type: String = "TEXT", body: String = "x") =
        MessageEntity(id = id, chatJid = "9@g.us", senderJid = "4@s.whatsapp.net", isFromMe = fromMe, timestamp = 1L, msgType = type, body = body)

    @Test
    fun localUnreadLineMatchesTheServiceRule() {
        val newestFirst = listOf(
            msg("m5"),
            msg("mine", fromMe = true),
            msg("sys", type = "SYSTEM"),
            msg("m4"),
            msg("blank", type = "UNKNOWN", body = ""),
            msg("m3"),
            msg("m2")
        )
        val local = localUnreadDividerFrom("9@g.us", 3, newestFirst)
        assertNotNull(local)
        assertEquals("m3", local!!.firstUnreadMessageId)
        assertEquals(3, local.unreadCount)
        val ids = newestFirst.filter { countsTowardUnreadDivider(it) }.map { it.id }
        val service = com.wa.beastclient.core.service.WaRealtimeService.resolveUnreadDividerState("9@g.us", 3, ids)
        assertEquals(service, local)
    }

    @Test
    fun localUnreadLineWaitsWhenNotEnoughIsLoaded() {
        assertNull(localUnreadDividerFrom("9@g.us", 5, listOf(msg("a"), msg("b"))))
        assertNull(localUnreadDividerFrom("9@g.us", 0, listOf(msg("a"))))
        // A message listed twice by the pager counts once.
        assertNull(localUnreadDividerFrom("9@g.us", 2, listOf(msg("a"), msg("a"))))
        assertFalse(countsTowardUnreadDivider(msg("x", fromMe = true)))
    }

    // --- List edge fade ---

    @Test
    fun edgeFadeStopsAreOrderedAndClearUnderTheBars() {
        val stops = scrollEdgeFadeStops(heightPx = 2000f, topEdgePx = 200f, bottomEdgePx = 150f, fadePx = 40f)
        val positions = stops.map { it.first }
        assertEquals(positions.sorted(), positions)
        assertTrue(positions.all { it in 0f..1f })
        // Clear under the header, solid in the middle, clear under the message bar.
        assertEquals(0f, stops[1].second, 0f)
        assertTrue(stops[1].first < 200f / 2000f)
        assertEquals(1f, stops[2].second, 0f)
        assertEquals(1f, stops[3].second, 0f)
        assertEquals(0f, stops[4].second, 0f)
        assertTrue(stops[4].first > (2000f - 150f) / 2000f)
    }

    @Test
    fun edgeFadeStaysValidWhenTheListIsSquashed() {
        // Keyboard open: bars overlap. Still ordered, no crash.
        val stops = scrollEdgeFadeStops(heightPx = 300f, topEdgePx = 250f, bottomEdgePx = 200f, fadePx = 40f)
        val positions = stops.map { it.first }
        assertEquals(positions.sorted(), positions)
        assertEquals(2, scrollEdgeFadeStops(0f, 10f, 10f, 10f).size)
    }

    // --- Photo viewer ---

    @Test
    fun backdropStaysBlackThroughMostOfTheShrink() {
        assertEquals(1f, mediaZoomBackdropAlpha(1f), 0.0001f)
        assertEquals(1f, mediaZoomBackdropAlpha(0.6f), 0.0001f)
        assertEquals(0f, mediaZoomBackdropAlpha(0f), 0.0001f)
        // Halfway through the shrink it's still mostly black (linear alpha was 0.5).
        assertTrue(mediaZoomBackdropAlpha(0.5f) > 0.85f)
        // Never goes backwards.
        var last = 0f
        for (i in 0..100) {
            val a = mediaZoomBackdropAlpha(i / 100f)
            assertTrue(a >= last)
            last = a
        }
    }

    @Test
    fun viewerBarsFadeInDuringTheGrowAndAreGoneEarlyInTheShrink() {
        assertEquals(0f, mediaChromeOpenGate(0.5f), 0f)
        assertEquals(0f, mediaChromeOpenGate(0.6f), 0.0001f)
        assertEquals(0.5f, mediaChromeOpenGate(0.8f), 0.0001f)
        assertEquals(1f, mediaChromeOpenGate(1f), 0.0001f)
    }
}
