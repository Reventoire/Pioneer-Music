package com.music.bitchord.pioneer

import com.music.bitchord.BuildConfig
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.discord.DiscordRPC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Verifies Milestone 1 release-safety defaults so Pioneer-Music builds remain decoupled
 * from upstream BitChord release endpoints and links unless explicitly configured.
 */
class ReleaseSafetyConfigTest {

    @Test
    fun `update apk prefix uses Pioneer-Music branding`() {
        assertEquals("Pioneer-Music-", BuildConfig.UPDATE_APK_PREFIX)
    }

    @Test
    fun `resolveReleaseApiUrl disables blank and non-https URLs`() {
        assertNull(AppUpdateChecker.resolveReleaseApiUrl(""))
        assertNull(AppUpdateChecker.resolveReleaseApiUrl("   "))
        assertNull(AppUpdateChecker.resolveReleaseApiUrl("http://insecure.example.com/releases"))
        assertEquals(
            "https://api.github.com/repos/example/Pioneer-Music/releases/latest",
            AppUpdateChecker.resolveReleaseApiUrl(
                "  https://api.github.com/repos/example/Pioneer-Music/releases/latest  ",
            ),
        )
    }

    @Test
    fun `default release and project URLs do not point to upstream BitChord`() {
        assertFalse(BuildConfig.UPDATE_RELEASE_API_URL.contains("kushagrasinghx/BitChord", ignoreCase = true))
        assertFalse(BuildConfig.UPDATE_RELEASE_API_URL.contains("bitchord.kushagrasingh.in", ignoreCase = true))
        assertFalse(DiscordRPC.PROJECT_URL.contains("kushagrasinghx/BitChord", ignoreCase = true))
        assertFalse(DiscordRPC.PROJECT_URL.contains("bitchord.kushagrasingh.in", ignoreCase = true))
    }
}
