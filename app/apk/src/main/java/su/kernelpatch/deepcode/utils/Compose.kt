package su.kernelpatch.deepcode.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import su.kernelpatch.deepcode.core.utils.TextHolder

@Composable
fun textHolder(holder: TextHolder) = holder.getText(LocalResources.current)
