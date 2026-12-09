package com.kent1ukr.glucochart.wear.ui.main

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.CircularProgressIndicator
import com.kent1ukr.glucochart.wear.R

/** The indeterminate circular indicator, the same kind of loader as the phone app. */
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.main_loading)
    CircularProgressIndicator(
        modifier = modifier.size(32.dp).semantics { contentDescription = description },
    )
}
