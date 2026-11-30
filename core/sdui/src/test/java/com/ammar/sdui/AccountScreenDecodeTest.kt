package com.ammar.sdui

import com.ammar.network.source.NetworkDataSource
import com.ammar.sdui.data.repository.SduiRepositoryImpl
import com.ammar.sdui.domain.model.SduiAppBar
import com.ammar.sdui.domain.model.SduiColumn
import com.ammar.sdui.domain.model.SduiIconButton
import com.ammar.sdui.domain.model.SduiMovieCard
import com.ammar.sdui.domain.model.SduiMovieCarousel
import com.ammar.sdui.domain.model.SduiProfileHeader
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.model.SduiSectionHeader
import com.ammar.sdui.domain.model.SduiText
import com.ammar.sdui.presentation.components.initials
import com.ammar.sdui.presentation.content
import com.ammar.sdui.presentation.registry.CineStreamRegistry
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.DecodeError
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The account screen exactly as the backend contract shows it. */
class AccountScreenDecodeTest {

    private val errors = mutableListOf<DecodeError>()
    private val blueprint = Blueprint(CineStreamRegistry, onDecodeError = { errors += it })

    private fun decode(fixture: String): SduiScreen {
        val json = requireNotNull(javaClass.classLoader?.getResource(fixture)).readText()
        val source = object : NetworkDataSource {
            override fun getScreenBlueprint(screenId: String, queryParams: Map<String, String>): Flow<Result<String>> =
                flowOf(Result.success(json))
        }
        val screen = runBlocking {
            SduiRepositoryImpl(source, blueprint).getScreen("account_screen").first().getOrThrow()
        }
        assertEquals(emptyList<DecodeError>(), errors)
        return screen
    }

    private fun SduiScreen.children() = (content as SduiColumn).children

    private fun node(json: String): SduiComponent {
        val body = blueprint.decodeScreen("""{"screen_id":"x","body":$json}""").body
        assertEquals(emptyList<DecodeError>(), errors)
        return body
    }

    private fun text(component: SduiComponent) = (component as SduiText).textContent

    @Test
    fun `the sample decodes`() {
        val screen = decode("account_screen.json")

        assertEquals("account_screen", screen.id)
        val appBar = (screen.body as SduiScaffold).toolbar as SduiAppBar
        val back = appBar.navigationIcon as SduiIconButton
        assertEquals("arrow_back", back.iconName)
        assertEquals("back", (back.action as NavigateAction).destination)
        assertEquals(emptyList<SduiComponent>(), appBar.actions)

        val (profile, moviesHeader, movies, tvHeader, tv) = screen.children()
        profile as SduiProfileHeader
        assertEquals("TukangCoding", profile.username)
        assertEquals("https://image.tmdb.org/t/p/w185/abcd.jpg", profile.avatarUrl)
        assertEquals("Favorite movies", text((moviesHeader as SduiSectionHeader).title))
        assertEquals("Favorite TV shows", text((tvHeader as SduiSectionHeader).title))

        val movie = (movies as SduiMovieCarousel).items.single() as SduiMovieCard
        assertNull("a null poster", movie.posterUrl)
        assertEquals("movie_detail_screen", (movie.action as NavigateAction).destination)
        val show = (tv as SduiMovieCarousel).items.single() as SduiMovieCard
        assertNull("TV shows lead nowhere", show.action)
    }

    @Test
    fun `empty lists are a line of text`() {
        val children = decode("account_screen_empty.json").children()

        assertEquals("No favorite movies yet", text(children[2]))
        assertEquals("No favorite TV shows yet", text(children[4]))
    }

    @Test
    fun `a profile may have no avatar`() {
        for (json in listOf(
            """{"type":"profile_header","avatar_url":null,"username":"u"}""",
            """{"type":"profile_header","username":"u"}"""
        )) {
            assertNull((node(json) as SduiProfileHeader).avatarUrl)
        }
    }

    @Test
    fun `an app bar may have a navigation icon or none`() {
        val title = """"title":{"type":"toolbar_title","text_content":"t"}"""
        val icon = """"navigation_icon":{"type":"icon_button","icon_name":"arrow_back"}"""

        assertEquals("arrow_back", ((node("""{"type":"app_bar",$title,$icon}""") as SduiAppBar)
            .navigationIcon as SduiIconButton).iconName)
        assertNull((node("""{"type":"app_bar",$title,"actions":[]}""") as SduiAppBar).navigationIcon)
        assertNull((node("""{"type":"app_bar",$title,"navigation_icon":null}""") as SduiAppBar).navigationIcon)
    }

    @Test
    fun `a movie card as it was sent before still decodes`() {
        val card = node(
            """{"type":"movie_card","movie_id":"1","poster_url":"https://image.tmdb.org/t/p/w500/a.jpg",
               "title":{"type":"text","text_content":"t"},
               "action":{"type":"navigation_action","destination":"movie_detail_screen","params":{"movie_id":"1"}}}"""
        ) as SduiMovieCard

        assertEquals("https://image.tmdb.org/t/p/w500/a.jpg", card.posterUrl)
    }

    @Test
    fun `initials come from up to two words`() {
        assertEquals("T", initials("TukangCoding"))
        assertEquals("AA", initials("ammar al ghifary"))
        assertEquals("JD", initials("  john_doe.99 "))
        assertEquals("𝐀", initials("𝐀bc"))
        assertEquals("?", initials(""))
        assertEquals("?", initials("__"))
    }
}
