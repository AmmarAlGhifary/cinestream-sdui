package com.ammar.sdui.presentation.registry

import android.util.Log
import com.ammar.sdui.domain.model.ApiAction
import com.ammar.sdui.domain.model.RouteAction
import com.ammar.sdui.domain.model.SduiToolbarSlot
import com.ammar.sdui.presentation.LocalToolbarTrailing
import com.ammar.sdui.domain.model.ShareAction
import com.ammar.sdui.domain.model.SduiAppBar
import com.ammar.sdui.domain.model.SduiButton
import com.ammar.sdui.domain.model.SduiColumn
import com.ammar.sdui.domain.model.SduiFeaturedHero
import com.ammar.sdui.domain.model.SduiFeaturedHeroDetail
import com.ammar.sdui.domain.model.SduiIconButton
import com.ammar.sdui.domain.model.SduiListItem
import com.ammar.sdui.domain.model.SduiMovieCard
import com.ammar.sdui.domain.model.SduiMovieCarousel
import com.ammar.sdui.domain.model.SduiProfileHeader
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.model.SduiSectionHeader
import com.ammar.sdui.domain.model.SduiSectionHeaderDetail
import com.ammar.sdui.domain.model.SduiText
import com.ammar.sdui.domain.model.SduiTextButton
import com.ammar.sdui.domain.model.SduiToolbarTitle
import com.ammar.sdui.domain.model.SduiVerticalList
import com.ammar.sdui.presentation.components.SdUiTextComponent
import com.ammar.sdui.presentation.components.SduiAppBarComponent
import com.ammar.sdui.presentation.components.SduiButtonComponent
import com.ammar.sdui.presentation.components.SduiColumnComponent
import com.ammar.sdui.presentation.components.SduiFeatureHeroDetailComponent
import com.ammar.sdui.presentation.components.SduiFeaturedHeroComponent
import com.ammar.sdui.presentation.components.SduiIconButtonComponent
import com.ammar.sdui.presentation.components.SduiListItemComponent
import com.ammar.sdui.presentation.components.SduiMovieCardComponent
import com.ammar.sdui.presentation.components.SduiMovieCarouselComponent
import com.ammar.sdui.presentation.components.SduiProfileHeaderComponent
import com.ammar.sdui.presentation.components.SduiScaffoldComponent
import com.ammar.sdui.presentation.components.SduiSectionHeaderComponent
import com.ammar.sdui.presentation.components.SduiSectionHeaderDetailComponent
import com.ammar.sdui.presentation.components.SduiTextButtonComponent
import com.ammar.sdui.presentation.components.SduiToolbarTitleComponent
import com.ammar.sdui.presentation.components.SduiVerticalListComponent
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.sduiActions
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.registry.sduiRegistry

/**
 * The wire vocabulary of the sdui-backend: every JSON `type` the client understands, bound to its
 * model and composable. Blueprint's stock components and actions come first, then CineStream's own,
 * which win where a name is shared. Anything not registered degrades to Blueprint's fallback (a labelled
 * placeholder in debug builds, nothing in release) instead of failing the screen.
 */
val CineStreamRegistry = sduiRegistry {
    include(DefaultSduiRegistry)
    sduiActions()

    // Layout
    component(SCAFFOLD_TYPE, SduiScaffold::class, SduiScaffold.serializer()) { c, mod, scope -> SduiScaffoldComponent(c, mod, scope) }
    component("app_bar", SduiAppBar::class, SduiAppBar.serializer()) { c, mod, scope -> SduiAppBarComponent(c, mod, scope) }
    component("column", SduiColumn::class, SduiColumn.serializer(), replace = true) { c, mod, scope -> SduiColumnComponent(c, mod, scope) }
    component(TOOLBAR_SLOT_TYPE, SduiToolbarSlot::class, SduiToolbarSlot.serializer()) { _, _, _ -> LocalToolbarTrailing.current() }
    component("section_header", SduiSectionHeader::class, SduiSectionHeader.serializer()) { c, mod, scope -> SduiSectionHeaderComponent(c, mod, scope) }
    component("section_header_detail", SduiSectionHeaderDetail::class, SduiSectionHeaderDetail.serializer()) { c, mod, scope -> SduiSectionHeaderDetailComponent(c, mod, scope) }
    component("vertical_list", SduiVerticalList::class, SduiVerticalList.serializer()) { c, mod, scope -> SduiVerticalListComponent(c, mod, scope) }

    // Content
    component("text", SduiText::class, SduiText.serializer(), replace = true) { c, mod, scope -> SdUiTextComponent(c, mod, scope) }
    component("toolbar_title", SduiToolbarTitle::class, SduiToolbarTitle.serializer()) { c, mod, _ -> SduiToolbarTitleComponent(c, mod) }

    // Media
    component("featured_hero", SduiFeaturedHero::class, SduiFeaturedHero.serializer()) { c, mod, scope -> SduiFeaturedHeroComponent(c, mod, scope) }
    component("featured_hero_detail", SduiFeaturedHeroDetail::class, SduiFeaturedHeroDetail.serializer()) { c, mod, scope -> SduiFeatureHeroDetailComponent(c, mod, scope) }
    component("movie_carousel", SduiMovieCarousel::class, SduiMovieCarousel.serializer()) { c, mod, scope -> SduiMovieCarouselComponent(c, mod, scope) }
    component("movie_card", SduiMovieCard::class, SduiMovieCard.serializer()) { c, mod, scope -> SduiMovieCardComponent(c, mod, scope) }
    component("movie_list_item", SduiListItem::class, SduiListItem.serializer()) { c, mod, scope -> SduiListItemComponent(c, mod, scope) }

    // Account
    component("profile_header", SduiProfileHeader::class, SduiProfileHeader.serializer()) { c, mod, _ -> SduiProfileHeaderComponent(c, mod) }

    // Interactive
    component("button", SduiButton::class, SduiButton.serializer(), replace = true) { c, mod, scope -> SduiButtonComponent(c, mod, scope) }
    component("text_button", SduiTextButton::class, SduiTextButton.serializer()) { c, mod, scope -> SduiTextButtonComponent(c, mod, scope) }
    component("icon_button", SduiIconButton::class, SduiIconButton.serializer(), replace = true) { c, mod, scope -> SduiIconButtonComponent(c, mod, scope) }

    // Actions
    action("api_action", ApiAction::class, ApiAction.serializer())
    action("share_action", ShareAction::class, ShareAction.serializer())
    // Takes NavigateAction off the stock name, so navigation_action can keep it.
    action("navigate", RouteAction::class, RouteAction.serializer(), replace = true)
    action("navigation_action", NavigateAction::class, NavigateAction.serializer())
}

/** Registry key of the synthetic [SduiScaffold] the repository builds from `toolbar` + `body`. Never sent by the server. */
internal const val SCAFFOLD_TYPE = "screen_scaffold"

/** Registry key of the synthetic [SduiToolbarSlot]. Never sent by the server. */
private const val TOOLBAR_SLOT_TYPE = "screen_toolbar_slot"

/**
 * The app's Blueprint instance. Hilt provides it to the repository (decoding) and to the app root,
 * which hands it to the UI through LocalSduiBlueprint. Each decode problem is logged with
 * `DecodeError.toString`, which leaves out the payload and any type string the registry does not know,
 * followed by a count per kind. No other server text is logged.
 */
object CineStreamBlueprint {
    val instance: Blueprint by lazy {
        Blueprint(
            registry = CineStreamRegistry,
            onDecodeError = { Log.w(TAG, it.toString()) },
            onDecoded = { _, errors ->
                if (errors.isNotEmpty()) {
                    Log.w(TAG, "Decoded with ${errors.size} problem(s): ${errors.groupingBy { it.kind }.eachCount()}")
                }
            },
        )
    }

    private const val TAG = "Blueprint"
}
