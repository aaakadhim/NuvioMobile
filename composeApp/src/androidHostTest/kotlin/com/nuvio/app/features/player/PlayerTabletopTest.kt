package com.nuvio.app.features.player

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
import android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
import android.graphics.Rect
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.core.view.allViews
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.ProvideWindowFold
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h840dp-port-xhdpi")
class PlayerTabletopTest : ExoPlayerSurfaceTestBase() {
    private val layouts = MutableStateFlow<WindowLayoutInfo?>(null)
    private val playerVisible = mutableStateOf(true)
    private lateinit var activity: Activity

    @Test
    fun openingInTabletopRespectsAZeroHeightCreaseEvenWithARestoredLock() {
        playerVisible.value = false
        showPlayer()
        compose.runOnIdle { reportLayout(Rect(0, 701, activity.window.decorView.width, 701)) }
        compose.runOnIdle {
            activity.requestedOrientation = SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            playerVisible.value = true
        }
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
            assertEquals(701, videoView().height)
        }
    }

    @Test
    fun clamshellCanRotateIntoTabletopAndBackDuringPlayback() {
        showPlayer()
        val video = compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
            players.single().reportState(Player.STATE_READY)
            reportLayout()
            videoView()
        }
        val originalHeight = video.height
        val hinge = Rect(0, 710, video.width, 752)
        val book = Rect(video.width / 2, 0, video.width / 2, originalHeight)
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
            reportLayout(book, FoldingFeature.Orientation.VERTICAL)
        }
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
            assertEquals(originalHeight, video.height)
            reportLayout(Rect(0, hinge.top, originalHeight, hinge.bottom))
        }
        compose.runOnIdle {
            assertEquals(originalHeight, video.height, "Ignore hinge bounds from the previous rotation")
            reportLayout(hinge)
        }
        val controls = compose.onNodeWithContentDescription("Lock player controls").assertIsDisplayed()
        assertTrue(controls.fetchSemanticsNode().boundsInRoot.top >= hinge.bottom)
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
            assertEquals(hinge.top, video.height)
            activity.onPictureInPictureModeChanged(true, activity.resources.configuration)
        }
        controls.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(originalHeight, video.height)
            activity.onPictureInPictureModeChanged(false, activity.resources.configuration)
        }
        compose.runOnIdle {
            assertEquals(hinge.top, video.height)
            reportLayout(book, FoldingFeature.Orientation.VERTICAL)
        }
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
            assertEquals(originalHeight, video.height)
            reportLayout(hinge, posture = FoldingFeature.State.FLAT)
        }
        compose.runOnIdle {
            assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
            assertEquals(originalHeight, video.height)
            assertEquals(1, players.size)
        }
    }

    private fun videoView() = activity.window.decorView.allViews.filterIsInstance<PlayerView>().single()

    private fun reportLayout(
        hinge: Rect? = null,
        direction: FoldingFeature.Orientation = FoldingFeature.Orientation.HORIZONTAL,
        posture: FoldingFeature.State = FoldingFeature.State.HALF_OPENED,
    ) {
        val feature = hinge?.let { rect ->
            mockk<FoldingFeature> {
                every { bounds } returns rect
                every { orientation } returns direction
                every { state } returns posture
            }
        }
        layouts.value = mockk { every { displayFeatures } returns listOfNotNull(feature) }
    }

    private fun showPlayer() {
        val events = layouts.filterNotNull()
        compose.setContent {
            val host = checkNotNull(LocalActivity.current)
            SideEffect { activity = host }
            ProvideWindowFold(events) {
                if (!playerVisible.value) return@ProvideWindowFold
                LockPlayerToLandscape()
                NuvioTheme {
                    PlayerScreen(
                        profileId = 1,
                        title = "Test movie",
                        sourceUrl = "https://example.test/video.mp4",
                        providerName = "Provider",
                        streamTitle = "Source",
                        streamSubtitle = null,
                        parentMetaId = "",
                        parentMetaType = "movie",
                        onBack = {},
                    )
                }
            }
        }
    }
}
