package app.redlib.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.redlib.mobile.data.model.VideoMedia

/**
 * Plays a Reddit video through the Redlib proxy. The HLS playlist is preferred because the
 * plain DASH MP4 that v.redd.it serves has no audio track; MP4 is used as a fallback.
 *
 * @param startMuted initial mute state; the speaker button toggles it.
 * @param showControls full transport controls (seek bar etc.). Off for inline feed autoplay.
 * @param onClick when set (feed mode), taps go here instead of to the player.
 * @param startPositionMs where to start, e.g. when an inline video is continued fullscreen.
 * @param onFullscreen when set, a fullscreen button appears in the bottom control bar; it receives
 *   the current position and the inline player pauses. Not used on iOS, whose player has its own.
 */
@Composable
expect fun VideoPlayer(
    video: VideoMedia,
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    loop: Boolean = false,
    startMuted: Boolean = false,
    showControls: Boolean = true,
    onClick: (() -> Unit)? = null,
    startPositionMs: Long = 0L,
    onFullscreen: ((positionMs: Long) -> Unit)? = null,
)

@Composable
fun MuteButton(muted: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (muted) "Unmute" else "Mute",
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}
