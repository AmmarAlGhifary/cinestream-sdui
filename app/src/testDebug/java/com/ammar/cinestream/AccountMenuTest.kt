package com.ammar.cinestream

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ammar.cinestream.auth.SignInHost
import com.ammar.cinestream.auth.SignInViewModel
import com.ammar.home.ui.HomeScreen
import com.ammar.home.viewmodel.HomeViewModel
import com.ammar.network.error.AppError
import com.ammar.network.session.Account
import com.ammar.network.session.SessionState
import com.ammar.sdui.domain.usecase.GetSduiScreenUseCase
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The account menu the app adds to the server's home toolbar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AccountMenuTest {

    @get:Rule
    val compose = createComposeRule()

    private val repository = FakeRepository(
        screen(
            """{"type":"column","children":[{"type":"text","text":"home content"}]}""",
            topBar = """{"type":"top_bar","title":{"type":"text","text":"CineStream"},
                "actions":[{"type":"icon_button","icon":"search","content_description":"search"}]}"""
        )
    )
    private val sessions = FakeSessions()
    private val signedIn = SessionState.SignedIn(Account("7", "tester"))
    private var accountOpens = 0
    private var signInTaps = 0

    private fun open(onSignIn: () -> Unit = { signInTaps++ }) {
        val viewModel = HomeViewModel(GetSduiScreenUseCase(repository), sessions)
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides CineStreamBlueprint.instance) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = {},
                    onNavigateToList = {},
                    onNavigateToSearch = {},
                    onNavigateToAccount = { accountOpens++ },
                    onSignIn = onSignIn
                )
            }
        }
    }

    private fun icon() = compose.onNodeWithContentDescription("Account")

    private fun tapIcon() {
        icon().performClick()
        compose.waitForIdle()
    }

    private fun assertSignedInItems() {
        compose.onNodeWithText("Signed in as tester").assertIsDisplayed()
        compose.onNodeWithText("Account").assertIsDisplayed()
        compose.onNodeWithText("Sign out").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertDoesNotExist()
    }

    @Test
    fun `signed out the icon is shown and its only item is sign in`() {
        open()

        compose.onNodeWithContentDescription("search").assertIsDisplayed()
        icon().assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertDoesNotExist()
        tapIcon()

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Account").assertDoesNotExist()
        compose.onNodeWithText("Sign out").assertDoesNotExist()
        compose.onNodeWithText("Signed in as tester").assertDoesNotExist()
    }

    @Test
    fun `sign in closes the menu and starts sign-in once`() {
        open()
        tapIcon()

        compose.onNodeWithText("Sign in").performClick()
        compose.waitForIdle()

        assertEquals(1, signInTaps)
        compose.onNodeWithText("Sign in").assertDoesNotExist()
        assertEquals(0, accountOpens)
    }

    @Test
    fun `the menu follows the session`() {
        open()
        icon().assertIsDisplayed()

        compose.runOnIdle { sessions.session.value = signedIn }
        compose.onNodeWithContentDescription("search").assertIsDisplayed()
        tapIcon()
        assertSignedInItems()
        compose.onNodeWithText("Account").performClick()
        compose.waitForIdle()

        compose.runOnIdle { sessions.session.value = SessionState.SignedOut }
        icon().assertIsDisplayed()
        tapIcon()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Sign out").assertDoesNotExist()
    }

    private fun openWithSignIn(opened: MutableList<String>, viewModel: SignInViewModel) {
        val home = HomeViewModel(GetSduiScreenUseCase(repository), sessions)
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides CineStreamBlueprint.instance) {
                SignInHost(viewModel, openPage = { opened += it; true })
                HomeScreen(
                    viewModel = home,
                    onNavigateToDetail = {},
                    onNavigateToList = {},
                    onNavigateToSearch = {},
                    onNavigateToAccount = {},
                    onSignIn = viewModel::signIn
                )
            }
        }
    }

    @Test
    fun `signing in from the menu opens the approval page, then the menu shows the account`() {
        val opened = mutableListOf<String>()
        val signIn = SignInViewModel(sessions)
        openWithSignIn(opened, signIn)
        tapIcon()

        compose.onNodeWithText("Sign in").performClick()
        compose.waitForIdle()
        assertEquals(listOf("https://tmdb.example/approve"), opened)

        compose.runOnIdle {
            signIn.onLink("cinestream://auth/tmdb?request_token=test-token&approved=true")
        }
        compose.waitForIdle()
        tapIcon()

        assertSignedInItems()
        assertEquals(2, repository.requests.size)
    }

    @Test
    fun `a second tap while the sign-in is starting does not start another`() {
        val opened = mutableListOf<String>()
        sessions.startGate = CompletableDeferred()
        openWithSignIn(opened, SignInViewModel(sessions))

        repeat(2) {
            tapIcon()
            compose.onNodeWithText("Sign in").performClick()
            compose.waitForIdle()
        }
        assertEquals(1, sessions.starts)

        compose.runOnIdle { sessions.startGate!!.complete(Unit) }
        compose.waitForIdle()
        assertEquals(1, opened.size)
    }

    @Test
    fun `a failed start from the menu shows the error dialog`() {
        sessions.start = Result.failure(AppError.NoConnection())
        openWithSignIn(mutableListOf(), SignInViewModel(sessions))
        tapIcon()

        compose.onNodeWithText("Sign in").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("No internet connection").assertIsDisplayed()
    }

    @Test
    fun `the menu names the account, and the name is not a button`() {
        sessions.session.value = signedIn
        open()
        compose.onNodeWithText("Sign out").assertDoesNotExist()

        tapIcon()

        compose.onNodeWithText("Signed in as tester").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Sign out").assertIsDisplayed()
    }

    @Test
    fun `account sits above sign out and opens the account page`() {
        sessions.session.value = signedIn
        open()
        compose.onNodeWithText("Account").assertDoesNotExist()
        tapIcon()

        val account = compose.onNodeWithText("Account").assertIsDisplayed()
        val above = account.getUnclippedBoundsInRoot().top
        assertTrue(above < compose.onNodeWithText("Sign out").getUnclippedBoundsInRoot().top)
        account.performClick()
        compose.waitForIdle()

        assertEquals(1, accountOpens)
        assertEquals(0, sessions.signOuts)
        compose.onNodeWithText("Sign out").assertDoesNotExist()
    }

    @Test
    fun `sign out ends the session and loads the screen again`() {
        sessions.session.value = signedIn
        open()
        tapIcon()

        compose.onNodeWithText("Sign out").performClick()
        compose.waitForIdle()

        assertEquals(1, sessions.signOuts)
        assertEquals(SessionState.SignedOut, sessions.session.value)
        assertEquals(2, repository.requests.size)
        icon().assertIsDisplayed()
        compose.onNodeWithText("Sign out").assertDoesNotExist()
        compose.onNodeWithText("home content").assertIsDisplayed()
        tapIcon()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun `a failed server call signs out without an error dialog`() {
        sessions.session.value = signedIn
        sessions.signOutAnswer = Result.failure(AppError.NoConnection())
        open()
        tapIcon()

        compose.onNodeWithText("Sign out").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("No internet connection").assertDoesNotExist()
        tapIcon()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
    }
}
