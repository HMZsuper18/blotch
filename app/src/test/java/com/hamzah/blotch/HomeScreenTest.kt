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
@Config(sdk = [34])
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeScreenRendersItsMainActions() {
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
        compose.onNodeWithText("Blotch").assertIsDisplayed()
        compose.onNodeWithText("Create room").assertExists()
        compose.onNodeWithText("Join room").assertExists()
    }
}
