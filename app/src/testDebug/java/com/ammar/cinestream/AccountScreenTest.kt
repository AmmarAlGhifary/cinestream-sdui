package com.ammar.cinestream

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ammar.account.state.AccountUiState
import com.ammar.account.ui.AccountScreen
import com.ammar.account.viewmodel.AccountViewModel
import com.ammar.network.error.AppError
import com.ammar.network.session.Account
import com.ammar.network.session.SessionState
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.usecase.GetSduiScreenUseCase
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.model.SduiScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The account screen and its ViewModel inside a real NavHost. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AccountScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun account(favorite: String) = screen(
        """{"type":"column","children":[
           {"type":"profile_header","avatar_url":null,"username":"tester"},
           {"type":"movie_card","movie_id":"550","poster_url":null,
            "title":{"type":"text","text_content":"$favorite"},
            "action":{"type":"navigation_action","destination":"movie_detail_screen","params":{"movie_id":"550"}}}]}""",
        toolbar = """{"type":"app_bar","title":{"type":"toolbar_title","text_content":"Account"},
            "navigation_icon":{"type":"icon_button","icon_name":"arrow_back",
              "action":{"type":"navigation_action","destination":"back"}}}"""
    )

    private val repository = FakeRepository(account("Fight Club"))
    private val sessions = FakeSessions().apply {
        session.value = SessionState.SignedIn(Account("7", "tester"))
    }
    private lateinit var navigation: NavHostController
    private lateinit var viewModel: AccountViewModel
    private var signInRequests = 0

    private fun open() {
        viewModel = AccountViewModel(GetSduiScreenUseCase(repository), sessions)
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides CineStreamBlueprint.instance) {
                navigation = rememberNavController()
                NavHost(navigation, startDestination = "home") {
                    composable("home") { Text("home screen") }
                    composable(ACCOUNT_ROUTE) {
                        AccountScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navigation.popBackStack() },
                            onSignedOut = { navigation.popBackStack("home", inclusive = false) },
                            onSignIn = { signInRequests++ },
                            onNavigateToDetail = { navigation.navigate("detail/$it") }
                        )
                    }
                    composable("detail/{movie_id}") { Text("detail ${it.arguments?.getString("movie_id")}") }
                }
            }
        }
        compose.runOnIdle { navigation.navigate(ACCOUNT_ROUTE) }
        compose.waitForIdle()
    }

    private fun run(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun route() = navigation.currentDestination?.route

    private fun refused(code: String): Result<SduiScreen> =
        Result.failure(AppError.Http(401, serverCode = code))

    @Test
    fun `opening asks for the account screen once`() {
        open()

        compose.onNodeWithText("tester").assertIsDisplayed()
        compose.onNodeWithText("Fight Club").assertIsDisplayed()
        assertEquals(listOf(emptyMap<String, String>()), repository.requests)
    }

    @Test
    fun `back pops the screen`() {
        open()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()

        assertEquals("home", route())
        compose.onNodeWithText("home screen").assertIsDisplayed()
    }

    @Test
    fun `returning from a movie loads the favorites again`() {
        open()
        tap("Fight Club")
        compose.onNodeWithText("detail 550").assertIsDisplayed()
        assertEquals(1, repository.requests.size)

        repository.next = account("Heat")
        run { navigation.popBackStack() }

        compose.onNodeWithText("Heat").assertIsDisplayed()
        compose.onNodeWithText("Fight Club").assertDoesNotExist()
        assertEquals(2, repository.requests.size)
    }

    @Test
    fun `pulling down loads the screen again`() {
        open()

        repository.next = account("Heat")
        // The drag starts inside the page: the toolbar above it does not scroll.
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.25f) }
        compose.waitForIdle()

        compose.onNodeWithText("Heat").assertIsDisplayed()
        assertEquals(2, repository.requests.size)
    }

    @Test
    fun `a failed refresh keeps the screen and offers retry`() {
        open()

        repository.next = Result.failure(AppError.NoConnection())
        run { viewModel.refreshScreen() }

        compose.onNodeWithText("No internet connection").assertIsDisplayed()
        compose.onNodeWithText("Fight Club").assertExists()
        repository.next = account("Heat")
        tap("Retry")
        compose.onNodeWithText("Heat").assertIsDisplayed()
    }

    @Test
    fun `signing out drops the screen and returns home`() {
        open()
        assertTrue((viewModel.uiState.value as AccountUiState.Success).screen.body is SduiScaffold)

        run { sessions.signedOutElsewhere() }

        assertEquals("home", route())
        assertEquals(AccountUiState.Loading, viewModel.uiState.value)
        assertEquals("nothing is asked for while signed out", 1, repository.requests.size)
    }

    @Test
    fun `signing out while the screen is underneath leaves it on return`() {
        open()
        tap("Fight Club")

        run { sessions.signedOutElsewhere() }
        assertEquals(AccountUiState.Loading, viewModel.uiState.value)
        run { navigation.popBackStack() }

        assertEquals("home", route())
    }

    @Test
    fun `signed out, the screen offers sign in and close`() {
        sessions.session.value = SessionState.SignedOut
        repository.next = refused("SIGN_IN_REQUIRED")
        open()

        compose.onNodeWithText("Sign in required").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
        tap("Sign in")
        assertEquals(1, signInRequests)

        repository.next = account("Heat")
        run {
            sessions.session.value = SessionState.SignedIn(Account("7", "tester"))
            sessions.accountChanges.tryEmit(Unit)
        }
        compose.onNodeWithText("Heat").assertIsDisplayed()
        assertEquals(ACCOUNT_ROUTE, route())
    }

    @Test
    fun `an expired session takes the screen with it`() {
        open()

        repository.next = refused("SESSION_EXPIRED")
        run { viewModel.refreshScreen() }

        compose.onNodeWithText("Session expired").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Fight Club").assertDoesNotExist()
        assertTrue(viewModel.uiState.value is AccountUiState.Error)
    }

    @Test
    fun `a session ended elsewhere is not shown again`() {
        open()
        tap("Fight Club")

        repository.next = refused("SIGN_IN_REQUIRED")
        sessions.session.value = SessionState.SignedOut
        run { navigation.popBackStack() }

        compose.onNodeWithText("Sign in required").assertIsDisplayed()
        compose.onNodeWithText("Fight Club").assertDoesNotExist()
    }

    @Test
    fun `a new sign-in never shows what the previous account loaded`() {
        open()
        tap("Fight Club")
        // The session dies elsewhere, which is not announced, and another account signs in.
        sessions.session.value = SessionState.SignedOut

        repository.next = Result.failure(AppError.NoConnection())
        run {
            sessions.session.value = SessionState.SignedIn(Account("8", "other"))
            sessions.accountChanges.tryEmit(Unit)
        }
        run { navigation.popBackStack() }

        compose.onNodeWithText("Fight Club").assertDoesNotExist()
        compose.onNodeWithText("tester").assertDoesNotExist()
        compose.onNodeWithText("No internet connection").assertIsDisplayed()
    }

    @Test
    fun `an error with nothing to show leads back`() {
        repository.next = Result.failure(AppError.NoConnection())
        open()

        tap("Go back")

        assertEquals("home", route())
    }
}
