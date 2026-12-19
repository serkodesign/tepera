package com.serkodesign.tepera.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.serkodesign.tepera.R

/** Іконка застосунку (72dp, кут 20.6dp) — той самий візерунок, що на екрані дозволів, але менший. */
@Composable
internal fun AppIconTile() {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(20.6.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_full),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxSize()
        )
    }
}
