package com.kent1ukr.cgmprovider.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import com.kent1ukr.cgmprovider.R

@Composable
fun SpinningGear(modifier: Modifier = Modifier) {
    val rotation by rememberInfiniteTransition(label = "gear").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1_500, easing = LinearEasing), RepeatMode.Restart),
        label = "gearRotation",
    )
    Icon(
        painter = painterResource(R.drawable.ic_gear),
        contentDescription = stringResource(R.string.main_loading),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(32.dp).rotate(rotation),
    )
}
