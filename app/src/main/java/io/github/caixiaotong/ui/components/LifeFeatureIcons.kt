package io.github.caixiaotong.ui.components

import io.github.caixiaotong.data.life.LifeFeature

internal fun lifeFeatureIcon(feature: LifeFeature) = when (feature) {
    LifeFeature.Water -> AppIcons.Water
    LifeFeature.Laundry -> AppIcons.Laundry
    LifeFeature.Ride -> AppIcons.Ride
}
