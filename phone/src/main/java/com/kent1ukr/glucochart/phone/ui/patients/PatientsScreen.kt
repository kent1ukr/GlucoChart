package com.kent1ukr.glucochart.phone.ui.patients

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.presentation.patients.LoadStatus
import com.kent1ukr.glucochart.core.presentation.patients.PatientsUiState
import com.kent1ukr.glucochart.core.presentation.patients.PatientsViewModel
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.ui.components.CenteredMessage
import com.kent1ukr.glucochart.phone.ui.components.CenteredProgress
import com.kent1ukr.glucochart.phone.ui.components.PhonePreviews
import com.kent1ukr.glucochart.phone.ui.components.PhoneTopBar
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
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
        onBack = onDone,
    )
}

@Composable
fun PatientsScreen(state: PatientsUiState, onSelect: (String) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { PhoneTopBar(title = stringResource(R.string.patients_title), onBack = onBack) },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().selectableGroup(), contentPadding = padding) {
            if (state.patients.isEmpty()) {
                item {
                    when (state.status) {
                        LoadStatus.LOADING -> CenteredProgress()
                        LoadStatus.FAILED -> CenteredMessage(stringResource(R.string.patients_error))
                        LoadStatus.LOADED -> CenteredMessage(stringResource(R.string.patients_empty))
                    }
                }
            }
            items(state.patients, key = { it.id }) { patient ->
                val selected = patient.id == state.selectedId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(patient.id) })
                        .padding(horizontal = 16.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(
                        patient.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            }
        }
    }
}

@PhonePreviews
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
            onBack = {},
        )
    }
}
