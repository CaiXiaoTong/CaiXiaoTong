package io.github.caixiaotong.ui.pages

import io.github.caixiaotong.data.GeneratedReferenceCatalog
import io.github.caixiaotong.platform.PlatformContext

internal actual fun referenceCatalogJson(context: PlatformContext): String =
    GeneratedReferenceCatalog.JSON
