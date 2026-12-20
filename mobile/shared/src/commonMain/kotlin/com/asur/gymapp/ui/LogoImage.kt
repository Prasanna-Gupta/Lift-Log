package com.asur.gymapp.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import liftlog.shared.generated.resources.Res
import liftlog.shared.generated.resources.stamp
import org.jetbrains.compose.resources.painterResource

/** The KineZen stamp, the same art the splash screen presses. */
@Composable
fun LogoImage(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.stamp),
        contentDescription = "KineZen logo",
        modifier = modifier
    )
}
