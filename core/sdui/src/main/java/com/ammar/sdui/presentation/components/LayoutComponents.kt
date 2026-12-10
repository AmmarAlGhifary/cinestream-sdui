package com.ammar.sdui.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ammar.sdui.domain.model.SduiAppBar
import com.ammar.sdui.domain.model.SduiColumn
import com.ammar.sdui.domain.model.SduiListItem
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.model.SduiVerticalList
import com.ammar.sdui.presentation.LocalToolbarTrailing
import io.github.ammaralghifary.blueprint.render.SduiScope

/**
 * True below a container that already scrolls vertically. A second vertical scroller there would be
 * measured with an infinite height and crash, so containers lay their content out in full instead.
 */
private val LocalInVerticalScroll = compositionLocalOf { false }

@Composable
fun SduiScaffoldComponent(model: SduiScaffold, modifier: Modifier, scope: SduiScope) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            model.toolbar?.let { scope.Render(it) }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            scope.Render(model.body)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SduiAppBarComponent(model: SduiAppBar, modifier: Modifier, scope: SduiScope) {
    val gestures = rememberGestureNavigation()
    TopAppBar(
        title = { scope.Render(model.title) },
        navigationIcon = {
            if (!gestures) model.navigationIcon?.let { scope.Render(it) }
        },
        actions = {
            model.actions.forEach { scope.Render(it) }
            LocalToolbarTrailing.current()
        },
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colorScheme.background,
            scrolledContainerColor = colorScheme.background,
            titleContentColor = colorScheme.onBackground,
            actionIconContentColor = colorScheme.onBackground
        )
    )
}

@Composable
fun SduiColumnComponent(model: SduiColumn, modifier: Modifier, scope: SduiScope) {
    if (LocalSduiSchema.current >= 2 || model.arrangement != null || model.scrollable) {
        StockLikeColumn(model, modifier, scope)
        return
    }
    val scrolling = if (LocalInVerticalScroll.current) Modifier else Modifier.verticalScroll(rememberScrollState())
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(scrolling)
    ) {
        CompositionLocalProvider(LocalInVerticalScroll provides true) {
            scope.RenderAll(model.children)
        }
    }
}

/**
 * A schema 2 column, laid out as Blueprint's own: it scrolls only when asked to. Blueprint's renderer
 * cannot draw it here, because the children are decoded with, and registered in, CineStream's registry.
 */
@Composable
private fun StockLikeColumn(model: SduiColumn, modifier: Modifier, scope: SduiScope) {
    val inScroll = LocalInVerticalScroll.current
    val scrolls = model.scrollable && !inScroll
    val base = if (scrolls) modifier.verticalScroll(rememberScrollState()) else modifier
    Column(
        modifier = base,
        verticalArrangement = when (model.arrangement) {
            "center" -> Arrangement.Center
            "end" -> Arrangement.Bottom
            "space_between" -> Arrangement.SpaceBetween
            "space_around" -> Arrangement.SpaceAround
            "space_evenly" -> Arrangement.SpaceEvenly
            else -> Arrangement.Top
        }
    ) {
        CompositionLocalProvider(LocalInVerticalScroll provides (inScroll || scrolls)) {
            scope.RenderAll(model.children) { child ->
                var childModifier: Modifier = Modifier
                child.modifier?.weight?.takeIf { it > 0f }?.let { childModifier = childModifier.weight(it) }
                when (child.modifier?.alignment) {
                    "start" -> childModifier = childModifier.align(Alignment.Start)
                    "center" -> childModifier = childModifier.align(Alignment.CenterHorizontally)
                    "end" -> childModifier = childModifier.align(Alignment.End)
                }
                childModifier
            }
        }
    }
}

@Composable
fun SduiVerticalListComponent(model: SduiVerticalList, modifier: Modifier, scope: SduiScope) {
    val padding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    val spacing = Arrangement.spacedBy(12.dp)
    if (LocalInVerticalScroll.current) {
        // The parent scrolls, so the list is as tall as its items.
        Column(
            modifier = modifier.fillMaxWidth().padding(padding),
            verticalArrangement = spacing
        ) {
            scope.RenderAll(model.items)
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = padding,
            verticalArrangement = spacing
        ) {
            items(model.items) { item ->
                CompositionLocalProvider(LocalInVerticalScroll provides true) {
                    scope.Render(item)
                }
            }
        }
    }
}

@Composable
fun SduiListItemComponent(model: SduiListItem, modifier: Modifier, scope: SduiScope) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { model.action?.let(scope::dispatch) },
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = model.posterUrl,
                contentDescription = "Movie Poster",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(100.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(8.dp))
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.title.textContent,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = model.subtitle.textContent,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
