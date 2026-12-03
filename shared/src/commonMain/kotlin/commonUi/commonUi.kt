package commonUi

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import commonUi.utils.SimColors
import org.jetbrains.compose.resources.painterResource
import sims_checklist.shared.generated.resources.Res
import sims_checklist.shared.generated.resources.arrow_back
import sims_checklist.shared.generated.resources.remove_done

@Composable
fun TopBarWithClearAction(
    caption: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onClear: () -> Unit
) = TopAppBar(
    title = { Text(caption) },
    navigationIcon = {
        IconButton(onClick = onBack) {
            Icon(painter = painterResource(Res.drawable.arrow_back), contentDescription = "Back button")
        }
    },
    actions = {
        IconButton(onClick = onClear, modifier = modifier) {
            Icon(painter = painterResource(Res.drawable.remove_done), contentDescription = "Uncheck all")
        }
    },
    colors = SimColors.topBarColors()
)

@Composable
expect fun Dialog(onDismissRequest: () -> Unit, title: String, text: String)
