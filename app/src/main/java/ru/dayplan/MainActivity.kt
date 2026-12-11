package ru.dayplan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DayPlanTheme {
                val model = viewModel {
                    PlanViewModel(PlanRepository(applicationContext.planStore), createSavedStateHandle())
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DayPlan(model)
                }
            }
        }
    }
}

@Serializable private data object Home : NavKey
@Serializable private data class Details(val id: String) : NavKey
@Serializable private data class Editor(val id: String? = null) : NavKey

@Composable
private fun DayPlan(model: PlanViewModel) {
    val stack = rememberNavBackStack(Home)
    val state by model.state.collectAsStateWithLifecycle()
    val write by model.writeStatus.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.refreshTime() }

    fun back() {
        if (stack.size > 1 && write != WriteStatus.Saving) stack.removeAt(stack.lastIndex)
    }

    LaunchedEffect(write) {
        when (write) {
            WriteStatus.Saved -> {
                if (stack.last() is Editor) back()
                model.acknowledge(write)
            }
            WriteStatus.Deleted, WriteStatus.Completed -> {
                if (stack.last() is Details) back()
                model.acknowledge(write)
            }
            WriteStatus.Failed, WriteStatus.Idle, WriteStatus.Saving -> Unit
        }
    }

    when (val plan = state) {
        PlanState.Loading -> Unit
        PlanState.ReadFailed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.load_failure))
                TextButton(onClick = model::retry) { Text(stringResource(R.string.retry)) }
            }
        }
        is PlanState.Ready -> NavDisplay(
            backStack = stack,
            onBack = ::back,
            entryProvider = entryProvider {
                entry<Home> {
                    HomeScreen(
                        date = plan.date,
                        today = plan.today,
                        activeEventId = plan.activeEventId,
                        events = plan.dayEvents,
                        markedDays = plan.markedDays,
                        onDate = model::selectDay,
                        onAdd = { if (stack.last() == Home) stack.add(Editor()) },
                        onOpen = { if (stack.last() == Home) stack.add(Details(it.id)) },
                    )
                }
                entry<Details> { route ->
                    val event = plan.dayEvents.firstOrNull { it.id == route.id }
                    if (event == null) {
                        LaunchedEffect(route) { if (stack.last() == route) back() }
                    } else {
                        DetailScreen(
                            event = event,
                            onBack = { if (stack.last() == route) back() },
                            onEdit = {
                                if (stack.last() == route && write == WriteStatus.Idle) stack.add(Editor(route.id))
                            },
                            onDelete = { model.delete(route.id) },
                            onComplete = if (event.id == plan.activeEventId) {
                                { if (stack.last() == route) model.complete(event.id) }
                            } else null,
                        )
                    }
                }
                entry<Editor> { route ->
                    EditorScreen(
                        date = plan.date,
                        initial = plan.dayEvents.firstOrNull { it.id == route.id },
                        onBack = { if (stack.last() == route) back() },
                        onSave = model::save,
                    )
                }
            },
        )
    }

    // Draw the ready screen immediately underneath the departing launch artwork.
    AnimatedVisibility(
        visible = state == PlanState.Loading,
        modifier = Modifier.fillMaxSize(),
        enter = EnterTransition.None,
        exit = fadeOut(tween(230)),
    ) {
        PlanLoadingScreen()
    }

    if (write == WriteStatus.Failed) {
        val dismiss = { model.acknowledge(WriteStatus.Failed) }
        AlertDialog(
            onDismissRequest = dismiss,
            text = { Text(stringResource(R.string.save_failure)) },
            confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.dismiss)) } },
        )
    }
}
