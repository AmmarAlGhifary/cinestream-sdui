package com.ammar.sdui.domain.model

import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiIdentifiable
import io.github.ammaralghifary.blueprint.model.SduiModifier
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * CineStream's own SDUI vocabulary, built on Blueprint's open SduiComponent / SduiAction.
 *
 * The JSON `type` strings are not declared here: they are bound in CineStreamRegistry, which is the
 * single place that maps a wire name to a model and a composable. The field names (@SerialName) are
 * unchanged from the previous hand-written engine, so the sdui-backend payloads stay valid.
 *
 * Navigation uses Blueprint's NavigateAction (registered as "navigation_action").
 *
 * `text`, `button`, `icon_button` and `column` are also stock Blueprint names, with other fields. Their
 * classes here read both shapes: a schema 1 node is drawn by CineStream, a schema 2 one as stock.
 */

// region Actions

/** @param body sent to the server as it arrived, so a boolean stays a boolean. */
@Serializable
data class ApiAction(
    val endpoint: String,
    val method: String,
    val body: JsonObject? = null
) : SduiAction

@Serializable
data class ShareAction(
    val content: String
) : SduiAction

/**
 * Blueprint's `navigate`, which a Blueprint cannot bind to NavigateAction while `navigation_action`
 * is bound to it. The renderer hands it to screens as a NavigateAction.
 */
@Serializable
data class RouteAction(
    val destination: String,
    val params: Map<String, String> = emptyMap()
) : SduiAction

// endregion

// region Layout

/** Screen chrome: the optional toolbar and the body. Built by [com.ammar.sdui.data.repository.SduiRepositoryImpl]. */
@Serializable
data class SduiScaffold(
    val toolbar: SduiComponent? = null,
    val body: SduiComponent,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiAppBar(
    val title: SduiComponent,
    val actions: List<SduiComponent> = emptyList(),
    /** Usually a back button. Not shown on devices that navigate by gestures. */
    @SerialName("navigation_icon")
    val navigationIcon: SduiComponent? = null,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiColumn(
    val children: List<SduiComponent> = emptyList(),
    override val modifier: SduiModifier? = null,
    val arrangement: String? = null,
    val scrollable: Boolean = false,
    override val id: String? = null
) : SduiComponent, SduiIdentifiable

/** Where the app's own toolbar content goes in a root `top_bar`. Added by the renderer. */
@Serializable
data class SduiToolbarSlot(
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiSectionHeader(
    val title: SduiComponent,
    @SerialName("action_button")
    val actionButton: SduiComponent? = null,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiSectionHeaderDetail(
    val title: SduiComponent,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiVerticalList(
    @SerialName("list_id")
    val listId: String? = null,
    val items: List<SduiComponent> = emptyList(),
    override val modifier: SduiModifier? = null
) : SduiComponent

// endregion

// region Content

@Serializable
data class SduiText(
    @SerialName("text_content")
    val v1Text: String? = null,
    override val modifier: SduiModifier? = null,
    val text: String? = null,
    val style: String? = null,
    @SerialName("max_lines")
    val maxLines: Int? = null,
    val align: String? = null,
    override val id: String? = null
) : SduiComponent, SduiIdentifiable {
    init {
        require(v1Text != null || text != null) { "A text needs text_content or text" }
    }

    val textContent: String get() = v1Text ?: text.orEmpty()
}

@Serializable
data class SduiToolbarTitle(
    @SerialName("text_content")
    val textContent: String,
    val alignment: String? = "start",
    val style: String? = "headline",
    override val modifier: SduiModifier? = null
) : SduiComponent

// endregion

// region Media

@Serializable
data class SduiFeaturedHero(
    @SerialName("image_url")
    val imageUrl: String,
    val title: SduiComponent,
    val description: SduiComponent,
    val buttons: List<SduiComponent> = emptyList(),
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiFeaturedHeroDetail(
    @SerialName("image_url")
    val imageUrl: String,
    val title: SduiComponent,
    val description1: SduiComponent,
    val description2: SduiComponent,
    val description3: SduiComponent,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiMovieCarousel(
    @SerialName("carousel_id")
    val carouselId: String,
    @SerialName("item_type")
    val itemType: String,
    val items: List<SduiComponent> = emptyList(),
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiMovieCard(
    @SerialName("movie_id")
    val movieId: String,
    /** Null when the movie has no poster. */
    @SerialName("poster_url")
    val posterUrl: String? = null,
    val title: SduiComponent,
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiListItem(
    @SerialName("movie_id")
    val movieId: String,
    @SerialName("poster_url")
    val posterUrl: String,
    val title: SduiText,
    val subtitle: SduiText,
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null
) : SduiComponent

// endregion

// region Account

@Serializable
data class SduiProfileHeader(
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val username: String,
    override val modifier: SduiModifier? = null
) : SduiComponent

// endregion

// region Interactive

@Serializable
data class SduiButton(
    val text: String,
    val style: String = "primary",
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null,
    val variant: String? = null,
    override val id: String? = null
) : SduiComponent, SduiIdentifiable

@Serializable
data class SduiTextButton(
    val text: String,
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null
) : SduiComponent

@Serializable
data class SduiIconButton(
    @SerialName("icon_name") val v1Icon: String? = null,
    val action: SduiAction? = null,
    override val modifier: SduiModifier? = null,
    val icon: String? = null,
    @SerialName("content_description") val contentDescription: String? = null,
    val tint: String? = null,
    override val id: String? = null
) : SduiComponent, SduiIdentifiable {
    init {
        require(v1Icon != null || icon != null) { "An icon button needs icon_name or icon" }
    }

    val iconName: String get() = v1Icon ?: icon.orEmpty()
}

// endregion
