package io.github.caixiaotong.ui.pages

import io.github.caixiaotong.ui.components.AppBackIcon
import io.github.caixiaotong.ui.components.AppCard as Card
import io.github.caixiaotong.ui.components.AppIconButton as IconButton
import io.github.caixiaotong.ui.components.AppSmallTopAppBar as SmallTopAppBar
import io.github.caixiaotong.ui.components.BarBlurHost
import io.github.caixiaotong.ui.components.BarBackdropContent
import io.github.caixiaotong.ui.components.BlurredBar
import io.github.caixiaotong.ui.components.topBarOverscroll
import androidx.compose.foundation.Image
import io.github.caixiaotong.ui.appIsDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caixiaotong.platform.AppConfig
import io.github.caixiaotong.platform.currentPlatformContext
import io.github.caixiaotong.platform.PlatformContext
import io.github.caixiaotong.platform.platformOpenUrl
import io.github.caixiaotong.platform.platformShowToast
import io.github.caixiaotong.shared.resources.Res
import io.github.caixiaotong.shared.resources.about_logo_mark
import io.github.caixiaotong.shared.resources.about_references
import io.github.caixiaotong.shared.resources.about_source_code
import io.github.caixiaotong.shared.resources.about_tab
import io.github.caixiaotong.shared.resources.about_wordmark
import io.github.caixiaotong.shared.resources.link_open_failed
import io.github.caixiaotong.shared.resources.source_code_url
import io.github.caixiaotong.shared.resources.source_repository
import io.github.caixiaotong.ui.nav.AppRoute
import io.github.caixiaotong.ui.components.effect.BgEffectBackground
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import io.github.caixiaotong.ui.nav.appNavTransitionSource
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.nav.transition.NavTransitionCorners

// ---------------------------------------------------------------------------
// Structure copied from the miuix example app's AboutPage (example/shared/src/
// commonMain/kotlin/AboutPage.kt): transparent collapsing top bar, fixed hero
// (icon / wordmark / version) that fades out element by element, OS3 flowing
// background, and a first list item anchored to the screen bottom (Spacer +
// fillParentMaxHeight) so the cards sit at the bottom of the first screen and
// scroll up as one. Only the artwork (our glass logo mark + wordmark) and the
// card rows differ from the original.
// ---------------------------------------------------------------------------

@Composable
internal fun AboutPage(
    padding: PaddingValues,
    isActive: Boolean,
    onOpenReferences: () -> Unit,
    onBack: (() -> Unit)? = null,
    blurTopBar: Boolean = false,
) {
    val context = currentPlatformContext()
    val sourceUrl = stringResource(Res.string.source_code_url)
    val linkOpenFailed = stringResource(Res.string.link_open_failed)
    val density = LocalDensity.current
    val inspectionMode = LocalInspectionMode.current
    val topAppBarScrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val lazyListState = rememberLazyListState()

    // 0 = resting, 1 = hero scrolled away; normalized over the hero spacer (the
    // example page's driver).
    val scrollProgress by remember {
        derivedStateOf {
            when {
                lazyListState.firstVisibleItemIndex > 0 -> 1f

                else -> {
                    val spacer = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == LOGO_SPACER_KEY }
                    if (spacer != null && spacer.size > 0) {
                        (lazyListState.firstVisibleItemScrollOffset.toFloat() / spacer.size).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
            }
        }
    }
    val collapsed by remember { derivedStateOf { scrollProgress == 1f } }

    val darkMode = appIsDarkTheme()
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (isRuntimeShaderSupported()) {
        rememberLayerBackdrop(backgroundColor = surface)
    } else {
        null
    }

    var heroHeightDp by remember { mutableStateOf(280.dp) }
    val heroSpacerHeight = heroHeightDp + 52.dp + HERO_EXTRA_TOP + 126.dp

    BarBlurHost(false, blurTopBar) {
    Scaffold(
        topBar = {
            // Match the demo: the hero stays unobscured until it has fully scrolled away.
            BlurredBar(topGradient = true, visible = collapsed) {
                SmallTopAppBar(
                    navigationIcon = { onBack?.let { IconButton(onClick = it) { AppBackIcon("返回") } } },
                    title = stringResource(Res.string.about_tab),
                    scrollBehavior = topAppBarScrollBehavior,
                    color = Color.Transparent,
                    titleColor = MiuixTheme.colorScheme.onSurface.copy(
                        alpha = ((scrollProgress - 0.35f) / 0.65f).coerceIn(0f, 1f),
                    ),
                    backgroundAlpha = { if (collapsed) 1f else 0f },
                    isContentScrolled = lazyListState.canScrollBackward,
                )
            }
        },
    ) { innerPadding ->
        val contentTopPadding = innerPadding.calculateTopPadding()

        BarBackdropContent(Modifier.fillMaxSize()) {
        BgEffectBackground(
            dynamicBackground = isActive && !inspectionMode,
            isFullSize = true,
            isDarkTheme = darkMode,
            modifier = Modifier.fillMaxSize(),
            bgModifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
            alpha = { 1f - scrollProgress },
        ) {
            // Fixed hero. Each element fades out in sequence — version first, then
            // the wordmark, then the icon — exactly like the example page.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = contentTopPadding + HERO_EXTRA_TOP + 52.dp)
                    .onSizeChanged { size ->
                        with(density) { heroHeightDp = size.height.toDp() }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GlassArtwork(
                    resource = Res.drawable.about_logo_mark,
                    backdrop = backdrop,
                    darkMode = darkMode,
                    blurRadius = 200f,
                    shape = RectangleShape,
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            val progress = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - progress
                            scaleX = 1f - (progress * 0.05f)
                            scaleY = 1f - (progress * 0.05f)
                        },
                )
                Spacer(Modifier.height(18.dp))
                GlassArtwork(
                    resource = Res.drawable.about_wordmark,
                    backdrop = backdrop,
                    darkMode = darkMode,
                    blurRadius = 150f,
                    shape = RoundedCornerShape(16.dp),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .width(224.dp)
                        .height(64.dp)
                        .graphicsLayer {
                            val progress = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                            alpha = 1f - progress
                            scaleX = 1f - (progress * 0.05f)
                            scaleY = 1f - (progress * 0.05f)
                        },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${AppConfig.VERSION_NAME}(${AppConfig.VERSION_CODE})",
                    modifier = Modifier.graphicsLayer {
                        val progress = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - progress
                        scaleX = 1f - (progress * 0.05f)
                        scaleY = 1f - (progress * 0.05f)
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 14.sp,
                )
                if (AppConfig.BUILD_COMMIT != "local") Text(
                    text = "源码版本 ${AppConfig.BUILD_COMMIT.take(7)}",
                    modifier = Modifier.graphicsLayer { alpha = (1f - scrollProgress * 8f).coerceIn(0f, 1f) },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                )
            }

            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("about-page-list")
                    .topBarOverscroll(topAppBarScrollBehavior)
                    .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = contentTopPadding,
                    start = 16.dp,
                    end = 16.dp,
                ),
            ) {
                item(key = LOGO_SPACER_KEY) {
                    // Hero area + the example page's 126dp scroll budget.
                    Spacer(Modifier.height(heroSpacerHeight))
                }
                item(key = "about") {
                    Box {
                        Spacer(Modifier.fillParentMaxHeight())
                        Column(
                            modifier = Modifier.padding(
                                bottom = padding.calculateBottomPadding() + 28.dp,
                            ),
                        ) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                ArrowPreference(
                                    title = stringResource(Res.string.about_source_code),
                                    endActions = {
                                        Text(
                                            text = stringResource(Res.string.source_repository),
                                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = { context.openLink(sourceUrl, linkOpenFailed) },
                                )
                                ArrowPreference(
                                    title = stringResource(Res.string.about_references),
                                    onClick = onOpenReferences,
                                    modifier = Modifier.appNavTransitionSource(AppRoute.References,
                                        containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                        corners = NavTransitionCorners(0.dp, 0.dp, CardDefaults.CornerRadius, CardDefaults.CornerRadius),
                                        sourceKey = "about-references"),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                item(key = "headerOverlap") {
                    Spacer(Modifier.height(contentTopPadding))
                }
            }
        }
    }
    }
    }
}

/**
 * Artwork whose pixels are replaced by a frosted sample of the background behind
 * it (the example app's glass title treatment): the image's alpha acts as the mask
 * via [BlendMode.DstIn].
 */
@Composable
private fun GlassArtwork(
    resource: DrawableResource,
    backdrop: LayerBackdrop?,
    darkMode: Boolean,
    blurRadius: Float,
    shape: Shape,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val blendColors = remember(darkMode) { aboutArtworkBlendColors(darkMode) }
    val effectModifier = if (backdrop != null) {
        Modifier.textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            noiseCoefficient = 0f,
            colors = BlurDefaults.blurColors(blendColors = blendColors),
            contentBlendMode = BlendMode.DstIn,
        )
    } else {
        Modifier
    }
    Image(
        painter = painterResource(resource),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.then(effectModifier),
    )
}

private fun aboutArtworkBlendColors(darkMode: Boolean): List<BlendColorEntry> =
    if (darkMode) {
        listOf(
            BlendColorEntry(Color(0xE6A1A1A1), BlurBlendMode.ColorDodge),
            BlendColorEntry(Color(0x4DE6E6E6), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xFF1AF500), BlurBlendMode.Lab),
        )
    } else {
        listOf(
            BlendColorEntry(Color(0xCC4A4A4A), BlurBlendMode.ColorBurn),
            BlendColorEntry(Color(0xFF4F4F4F), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xFF1AF200), BlurBlendMode.Lab),
        )
    }

private fun PlatformContext.openLink(url: String, failMessage: String) {
    platformOpenUrl(this, url) { opened -> if (!opened) platformShowToast(this, failMessage) }
}

private const val LOGO_SPACER_KEY = "logoSpacer"

private val HERO_EXTRA_TOP = 40.dp
