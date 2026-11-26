package com.hamzah.blotch

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamzah.blotch.ui.BlotchTheme
import com.hamzah.blotch.ui.screens.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-xxhdpi")
class ArabicHomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeScreenUsesArabicStringsAndRtlLayout() {
        compose.setContent {
            BlotchTheme {
                HomeScreen(
                    state = RoomUiState(),
                    onNameChange = {},
                    onAvatar = {},
                    onCreate = {},
                    onJoin = {}
                )
            }
        }
        compose.onNodeWithText("بلوتش").assertIsDisplayed()
        compose.onNodeWithText("اعمل روم").assertExists()
        compose.onNodeWithText("ادخل روم").assertExists()
    }
}
