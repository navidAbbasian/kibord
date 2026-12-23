package com.navidabbasian.kibord.online.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.online.AccountAction
import com.navidabbasian.kibord.online.AccountState
import com.navidabbasian.kibord.protocol.UserDto
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class AccountContentTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val state = mutableStateOf(AccountState())
    private var submitted = emptyList<String>()
    private var logout = false

    private fun start() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme {
                    AccountContent(
                        state.value,
                        onLogin = { u, p -> submitted = listOf(u, p) },
                        onRegister = { u, p, d -> submitted = listOf(u, p, d) },
                        onCheck = { submitted = listOf(it) },
                        onGuest = { submitted = listOf("guest") },
                        onLogout = { logout = true }, onHome = {}, onEdit = {}, onRetry = {},
                    )
                }
            }
        }
    }

    private fun type(label: String, value: String) {
        rule.onNodeWithContentDescription(label).performScrollTo().performTextInput(value)
    }

    @Test fun loginAndRegistrationAreDistinctAndPasswordIsClearedOnModeChange() {
        start()
        type("نام کاربری", "player")
        type("رمز عبور", "old-pass")
        rule.onNodeWithText("ورود به حساب").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("player", "old-pass"), submitted) }
        rule.onNodeWithText("ثبت‌نام").performScrollTo().performClick()
        rule.onNodeWithText("بررسی").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("player"), submitted) }
        type("نام نمایشی", "علی")
        type("رمز عبور", "new-pass")
        rule.onNodeWithText("ساخت حساب").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("player", "new-pass", "علی"), submitted) }
    }

    @Test fun guestAndLogoutNeedNoCredentialsAndExitNeedsConfirmation() {
        start()
        rule.onNodeWithText("ورود به‌عنوان مهمان").performScrollTo().performClick()
        rule.runOnIdle {
            assertEquals(listOf("guest"), submitted)
            state.value = AccountState(user = UserDto("1", "guest_1", "مهمان ۱", true))
        }
        rule.onNodeWithText("حساب مهمان").assertExists()
        rule.onNodeWithText("خروج از حساب").performScrollTo().performClick()
        rule.runOnIdle { assertFalse(logout) }
        rule.onNodeWithText("خروج").performClick()
        rule.runOnIdle { assertTrue(logout) }
    }

    @Test fun loadingDisablesInput() {
        state.value = AccountState(busy = AccountAction.LOGIN)
        start()
        rule.onNodeWithContentDescription("نام کاربری").assertIsNotEnabled()
        rule.onNodeWithText("در حال ورود…").assertExists()
    }
}
