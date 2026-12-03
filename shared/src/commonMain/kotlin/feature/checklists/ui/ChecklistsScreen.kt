package feature.checklists.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import commonUi.TopBarWithClearAction
import commonUi.onboarding.LocalOnboardingRevealState
import commonUi.onboarding.OnboardingHint
import commonUi.onboarding.OnboardingHost
import commonUi.onboarding.OnboardingScreen
import commonUi.onboarding.onboardingHint
import commonUi.onboarding.onboardingHintIfOnly
import commonUi.onboarding.rememberVisibleAnchor
import commonUi.utils.SimColors
import commonUi.utils.largeWithShadow
import commonUi.utils.mySnackbarHost
import feature.checklistDetails.model.ChecklistCategory
import feature.checklists.Checklists
import feature.checklists.ChecklistsUiEvent
import feature.checklists.ChecklistsViewState
import org.jetbrains.compose.resources.painterResource
import sims_checklist.shared.generated.resources.Res
import sims_checklist.shared.generated.resources.done

@Composable
fun ChecklistsScreen(component: Checklists) {
    OnboardingHost(
        controller = component.onboarding,
        screen = OnboardingScreen.Checklists,
    ) {
        ChecklistsContent(component)
    }
}

@Composable
fun ChecklistsContent(component: Checklists) {

    val state: State<ChecklistsViewState> = component.state.subscribeAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        component.onEvent(ChecklistsUiEvent.Refresh)
    }

    state.value.snackBar?.let {
        LaunchedEffect(snackbarHostState) {
            val result = snackbarHostState.showSnackbar(it.message, it.button, false, SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) component.onEvent(it.event)
        }
    }

    Scaffold(
        snackbarHost = mySnackbarHost(snackbarHostState),
        topBar = {
            TopBarWithClearAction(
                caption = state.value.caption,
                modifier = Modifier.onboardingHint(OnboardingHint.ResetChecklist),
                onBack = { component.onEvent(ChecklistsUiEvent.Back) },
                onClear = { component.onEvent(ChecklistsUiEvent.ConfirmClear) }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { paddingValues ->

        val lazyState = rememberLazyListState()
        val firstProcedural by lazyState.rememberVisibleAnchor(state.value.list) {
            it.category == ChecklistCategory.PROCEDURE
        }
        val firstNonNormal by lazyState.rememberVisibleAnchor(state.value.list) {
            it.category == ChecklistCategory.NON_NORMAL
        }
        val overlayShown = LocalOnboardingRevealState.current?.isVisible == true

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            state = lazyState,
            userScrollEnabled = !overlayShown,
        ) {

            itemsIndexed(
                items = state.value.list,
                key = { _, checklist -> checklist.id }
            ) { index, checklist ->
                val (containerColor, contentColor) = SimColors.checklistCardColors(checklist.category, checklist.isCompleted)
                Card(
                    modifier = Modifier
                        .onboardingHintIfOnly(OnboardingHint.ProceduralChecklist) { index == firstProcedural }
                        .onboardingHintIfOnly(OnboardingHint.EmergencyChecklist) { index == firstNonNormal }
                        .padding(vertical = 1.dp),
                    elevation = CardDefaults.elevatedCardElevation(12.dp),
                    colors = CardDefaults.cardColors(containerColor = containerColor)
                ) {
                    Box(
                        modifier = Modifier.clickable { component.onEvent(ChecklistsUiEvent.SelectChecklist(checklist.id)) }
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = checklist.caption.uppercase(),
                            modifier = Modifier.fillMaxWidth(),
                            color = contentColor,
                            textAlign = TextAlign.Center,
                            style = largeWithShadow()
                        )
                        if (checklist.isCompleted && checklist.category != ChecklistCategory.NORMAL) {
                            Icon(
                                painter = painterResource(Res.drawable.done),
                                contentDescription = "Completed",
                                modifier = Modifier.align(Alignment.CenterEnd),
                                tint = contentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

