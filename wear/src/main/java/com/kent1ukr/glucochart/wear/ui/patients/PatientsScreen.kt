package com.kent1ukr.glucochart.wear.ui.patients

import com.kent1ukr.glucochart.core.presentation.patients.PatientsViewModel
import com.kent1ukr.glucochart.core.presentation.patients.PatientsUiState
import com.kent1ukr.glucochart.core.presentation.patients.LoadStatus
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.wear.ui.main.LoadingIndicator
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PatientsRoute(
    onDone: () -> Unit,
    viewModel: PatientsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PatientsScreen(
        state = state,
        onSelect = { id ->
            viewModel.select(id)
            onDone()
        },
    )
}

@Composable
fun PatientsScreen(
    state: PatientsUiState,
    onSelect: (String) -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(contentPadding = contentPadding, state = listState) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(stringResource(R.string.patients_title))
                }
            }
            if (state.patients.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (state.status) {
                            LoadStatus.LOADING -> LoadingIndicator(Modifier.padding(vertical = 24.dp))
                            LoadStatus.FAILED -> Message(stringResource(R.string.patients_error))
                            LoadStatus.LOADED -> Message(stringResource(R.string.patients_empty))
                        }
                    }
                }
            }
            items(state.patients, key = { it.id }) { patient ->
                RadioButton(
                    selected = patient.id == state.selectedId,
                    onSelect = { onSelect(patient.id) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    label = { Text(patient.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(vertical = 16.dp),
    )
}

@WearPreviewDevices
@Composable
private fun PatientsScreenPreview() {
    GlucoChartTheme {
        PatientsScreen(
            state = PatientsUiState(
                patients = listOf(Patient("1", "Anna", "Smith"), Patient("2", "Bob", "Jones")),
                selectedId = "1",
                status = LoadStatus.LOADED,
            ),
            onSelect = {},
        )
    }
}
