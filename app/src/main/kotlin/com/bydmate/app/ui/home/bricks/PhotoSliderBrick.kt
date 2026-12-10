package com.bydmate.app.ui.home.bricks

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.photos.FolderListing
import com.bydmate.app.fork.bricks.photos.LastShown
import com.bydmate.app.fork.bricks.photos.PhotoCache
import com.bydmate.app.fork.bricks.photos.PhotoFolder
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.graphite.CardHeader
import com.bydmate.app.ui.home.graphite.GALLERY_FADE_MS
import com.bydmate.app.ui.home.graphite.GALLERY_PHOTOS
import com.bydmate.app.ui.home.graphite.GalleryDots
import com.bydmate.app.ui.home.graphite.LocalGr
import com.bydmate.app.ui.home.graphite.galleryShade
import com.bydmate.app.ui.home.graphite.grCard
import com.bydmate.app.ui.home.graphite.rememberGalleryFilter
import com.bydmate.app.ui.home.graphite.rememberGalleryZoom
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.PhotoDoc
import com.bydmate.bricks.PhotoExtra
import com.bydmate.bricks.PhotoSettings
import com.bydmate.bricks.PxSize
import com.bydmate.bricks.photoCacheName
import com.bydmate.bricks.photoTarget
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Where the slider's photos come from: the five built-ins, or the photos of a folder. */
sealed interface SlideSource {
    data object Builtin : SlideSource
    data class Folder(val treeUri: String, val docs: List<PhotoDoc>) : SlideSource
}

/** The folder's photos when it has a folder and they were listed; else (no folder, empty, no access, not yet) the built-ins. */
internal fun slideSource(settings: PhotoSettings, listing: FolderListing?): SlideSource {
    val dir = settings.dirUri ?: return SlideSource.Builtin
    return if (listing is FolderListing.Ok && listing.docs.isNotEmpty()) SlideSource.Folder(dir, listing.docs) else SlideSource.Builtin
}

/** A folder's listing tagged with the folder it was made for. */
data class DirListing(val dir: String, val listing: FolderListing)

/**
 * The listing of [dir] from [tagged]; null while [tagged] is another folder's (a changed folder, its new
 * listing not there yet), so a new folder is never shown with the old folder's photos.
 */
internal fun listingFor(dir: String?, tagged: DirListing?): FolderListing? =
    if (dir != null && tagged != null && tagged.dir == dir) tagged.listing else null

/** The photo after [current] of [count], round; one photo or none stays at 0. */
internal fun nextIndex(current: Int, count: Int): Int = if (count <= 1) 0 else (current + 1) % count

/** Dots are drawn for this many photos. */
private const val DOTS_MIN = 2
private const val DOTS_MAX = 12
private val DOTS_RANGE = DOTS_MIN..DOTS_MAX

/** The caption's bottom shade under skins other than «Graphite»: the card's colour at this alpha, from this height down. */
private const val CAPTION_SHADE_ALPHA = 0.6f
private const val CAPTION_SHADE_FROM = 0.55f
private val CAPTION_PAD_H = 14.dp
private val CAPTION_PAD_BOTTOM = 12.dp
private val CAPTION_ICON = 22.dp
private val CAPTION_GAP = 8.dp
private val CAPTION_TEXT = 20.sp

/** One folder photo on screen: its place in the listing and its small decoded copy. */
private class Slide(val index: Int, val image: ImageBitmap)

/** What the slider draws now. */
private sealed interface Showing {
    /** A folder is set but not listed or its first photo not decoded yet: the card alone. */
    data object Loading : Showing
    data class Builtin(val index: Int) : Showing
    /** A data class over the slide's identity: a recomposition is no new target for the fade. */
    data class Folder(val slide: Slide, val count: Int) : Showing
}

/**
 * «Слайдер фото» (Ruling 15): the photos of the chosen folder, or the five built-in Leopard 5 photos,
 * one every `interval` seconds with the gallery's fade and slow zoom, the caption and the dots. Under
 * «Graphite» it is the Graphite home's photo card (filter and shade); under other skins the skin's card
 * with a bottom shade. Folder photos are cropped and scaled once into the cache, off Main, one at a time;
 * only the current and the next picture are held. Display only: a long press still opens the editor.
 */
@Composable
fun PhotoSliderBrick(instance: BrickInstance) {
    val settings = remember(instance.settings.extra) { PhotoExtra.read(instance.settings.extra) }
    val title = instance.settings.title ?: stringResource(R.string.bricks_photos_default_title)
    if (LocalBrickSkin.current.graphite) {
        val g = LocalGr.current
        Box(Modifier.fillMaxSize().grCard(g, photo = true)) {
            SliderBody(instance.id, settings, rememberGalleryFilter(g)) { showing ->
                Box(Modifier.fillMaxSize().galleryShade(g))
                Column(Modifier.fillMaxSize().padding(horizontal = px(34), vertical = px(30))) {
                    CardHeader(R.drawable.gr_ic_car, title)
                }
                Dots(showing, Modifier.align(Alignment.BottomEnd).padding(end = px(30), bottom = px(22)))
            }
        }
    } else {
        BrickCard {
            Box(Modifier.fillMaxSize()) {
                SliderBody(instance.id, settings, null) { showing -> SkinCaption(title, showing) }
            }
        }
    }
}

/** The caption under a skin other than «Graphite»: a bottom shade of the card's colour, the car icon and title, the dots. */
@Composable
private fun BoxScope.SkinCaption(title: String, showing: Showing) {
    val p = SkinState.palette
    val shade = p.cardSurface.copy(alpha = CAPTION_SHADE_ALPHA)
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(CAPTION_SHADE_FROM to Color.Transparent, 1f to shade))
        },
    )
    Row(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = CAPTION_PAD_H, end = CAPTION_PAD_H, bottom = CAPTION_PAD_BOTTOM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.gr_ic_car), contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(CAPTION_ICON))
        Text(
            title, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = CAPTION_TEXT),
            modifier = Modifier.weight(1f).padding(start = CAPTION_GAP),
        )
        Dots(showing, Modifier.padding(start = CAPTION_GAP))
    }
}

@Composable
private fun Dots(showing: Showing, modifier: Modifier) {
    val (count, index) = when (showing) {
        is Showing.Builtin -> GALLERY_PHOTOS.size to showing.index
        is Showing.Folder -> showing.count to showing.slide.index
        Showing.Loading -> return
    }
    if (count in DOTS_RANGE) GalleryDots(count, index, modifier)
}

/**
 * The photos filling the card, zoomed and faded as the gallery's, then [over] (shade, caption, dots).
 * The card's pixels give the cache's target size; the folder is listed on IO for the folder and the size.
 */
@Composable
private fun SliderBody(
    brickId: String,
    settings: PhotoSettings,
    filter: ColorFilter?,
    over: @Composable BoxScope.(Showing) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val target = remember(constraints.maxWidth, constraints.maxHeight) {
            photoTarget(constraints.maxWidth.coerceAtLeast(1), constraints.maxHeight.coerceAtLeast(1))
        }
        val showing = rememberShowing(brickId, settings, target)
        val zoom = rememberGalleryZoom()
        Crossfade(
            targetState = showing, animationSpec = tween(GALLERY_FADE_MS), label = "photo",
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom.value
                scaleY = zoom.value
            },
        ) { s ->
            val painter: Painter? = when (s) {
                is Showing.Builtin -> painterResource(GALLERY_PHOTOS[s.index])
                is Showing.Folder -> remember(s.slide) { BitmapPainter(s.slide.image) }
                Showing.Loading -> null
            }
            if (painter != null) {
                Image(painter, contentDescription = null, contentScale = ContentScale.Crop, colorFilter = filter, modifier = Modifier.fillMaxSize())
            }
        }
        over(showing)
    }
}

/** What each slider showed last in this process (the open lag, owner 2026-12-10): its folder's listing, the slide, the built-in. */
private val lastListing = LastShown<String, FolderListing>()
private val lastSlide = LastShown<Pair<SlideSource, PxSize>, Slide>()
private val lastBuiltin = LastShown<Unit, Int>()

/**
 * What to show: the built-ins on their timer, or the folder's photos prepared one ahead. A reopened screen starts from
 * what this brick showed last (the folder's last listing, the last slide at this size), so no empty card and no fade.
 */
@Composable
private fun rememberShowing(brickId: String, settings: PhotoSettings, target: PxSize): Showing {
    val context = LocalContext.current.applicationContext
    val dir = settings.dirUri
    var tagged by remember { mutableStateOf(dir?.let { d -> lastListing.get(brickId, d)?.let { DirListing(d, it) } }) }
    LaunchedEffect(dir, target) {
        tagged = dir?.let { d -> DirListing(d, PhotoFolder.list(context, d).also { lastListing.put(brickId, d, it) }) }
    }
    val listing = listingFor(dir, tagged)
    val source = slideSource(settings, listing)
    val intervalMs = settings.intervalS * 1000L

    var builtin by remember {
        mutableIntStateOf(lastBuiltin.get(brickId, Unit) ?: Random.nextInt(GALLERY_PHOTOS.size).also { lastBuiltin.put(brickId, Unit, it) })
    }
    var slide by remember(source, target) { mutableStateOf(lastSlide.get(brickId, source to target)) }
    var broken by remember(source, target) { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // The built-ins cycle whenever they are shown: no folder, or a folder none of whose photos opens.
    val builtinsShown = source == SlideSource.Builtin || broken
    LaunchedEffect(builtinsShown, intervalMs, lifecycle) {
        if (!builtinsShown) return@LaunchedEffect
        // Only while the screen is started: no recomposition nobody sees.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(intervalMs)
                builtin = nextIndex(builtin, GALLERY_PHOTOS.size)
                lastBuiltin.put(brickId, Unit, builtin)
            }
        }
    }
    LaunchedEffect(source, target, intervalMs, lifecycle) {
        if (source !is SlideSource.Folder) return@LaunchedEffect
        val docs = source.docs
        // A new listing or size: every other cached file of this brick is stale.
        PhotoCache.prune(context, brickId, docs.map { photoCacheName(it.id, it.modifiedMs, it.sizeBytes, target.w, target.h) }.toSet())
        // Not while the screen is stopped: no decoding nobody sees.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (broken) return@repeatOnLifecycle
            var i = slide?.index ?: -1
            if (i < 0) {
                // The first photo that opens; none at all is a broken folder: the built-ins.
                val first = docs.indices.firstNotNullOfOrNull { k ->
                    loadSlide(context, brickId, source.treeUri, docs[k], target)?.let { Slide(k, it) }
                }
                if (first != null) {
                    slide = first
                    lastSlide.put(brickId, source to target, first)
                    i = first.index
                }
                if (i < 0) {
                    broken = true
                    return@repeatOnLifecycle
                }
            }
            while (docs.size > 1) {
                val ni = nextIndex(i, docs.size)
                // The next one is made during the current interval: then only these two are held.
                val next = coroutineScope {
                    val made = async { loadSlide(context, brickId, source.treeUri, docs[ni], target) }
                    delay(intervalMs)
                    made.await()
                }
                if (next != null) {
                    val made = Slide(ni, next)
                    slide = made
                    lastSlide.put(brickId, source to target, made)
                }
                i = ni
            }
        }
    }

    val current = slide
    return when {
        source is SlideSource.Folder && broken -> Showing.Builtin(builtin)
        source is SlideSource.Folder && current != null -> Showing.Folder(current, source.docs.size)
        source is SlideSource.Folder -> Showing.Loading
        // A folder is set but not listed yet: no flash of a built-in before its photos.
        dir != null && listing == null -> Showing.Loading
        else -> Showing.Builtin(builtin)
    }
}

/** [doc]'s cached picture at [target] (made if missing), decoded on IO; null on any failure. */
private suspend fun loadSlide(
    context: android.content.Context,
    brickId: String,
    treeUri: String,
    doc: PhotoDoc,
    target: PxSize,
): ImageBitmap? {
    val file = PhotoCache.prepare(context, brickId, treeUri, doc, target) ?: return null
    return withContext(Dispatchers.IO) {
        try {
            BitmapFactory.decodeFile(file.path)?.asImageBitmap()
        } catch (@Suppress("SwallowedException") e: OutOfMemoryError) { // too big for this device: no slide, not a crash
            null
        }
    }
}
