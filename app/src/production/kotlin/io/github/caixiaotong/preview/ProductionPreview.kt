package io.github.caixiaotong.preview

import android.content.Intent

internal fun installPreviewFixtures() = Unit
internal fun UiPreview.requested(intent: Intent) = false
internal fun UiPreview.lostRequested(intent: Intent) = false
