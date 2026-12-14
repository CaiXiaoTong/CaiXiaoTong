package io.github.caixiaotong.ui.pages

import io.github.caixiaotong.platform.PlatformContext

interface AndroidReferenceCatalog {
    fun referenceCatalogJson(): String
}

internal actual fun referenceCatalogJson(context: PlatformContext): String =
    (context.androidContext.applicationContext as AndroidReferenceCatalog).referenceCatalogJson()
