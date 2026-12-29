package com.lidesheng.hyperlyric.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.symbol.SymbolCategory
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Exact solid badge colors from 设置_17.apk:
// - WiFi (ic_wifi_settings.xml): #FF3482FF
// - Notification & Status Bar (ic_notification_center.xml): #FFFA382E
// - More Connectivity (ic_device_connection.xml): #FF8C9DB0
val HomeEntryIconLyricSourceColor = Color(0xFF00B4D8)
val HomeEntryIconLyricColor = Color(0xFF3482FF)
val HomeEntryIconMediaCardColor = Color(0xFFFA382E)
val HomeEntryIconSettingsColor = Color(0xFF8C9DB0)

@Composable
fun PreferenceStartIcon(
    symbol: VariableSymbol,
    rotationDegrees: Float = 0f,
) {
    PreferenceStartIcon(
        painter = rememberSymbolPainter(symbol = symbol, defaultSize = 24.dp),
        rotationDegrees = rotationDegrees,
    )
}

@Composable
fun PreferenceStartIcon(
    painter: Painter,
    rotationDegrees: Float = 0f,
) {
    Icon(
        painter = painter,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurface,
        modifier = Modifier
            .padding(end = 8.dp)
            .size(24.dp)
            .then(if (rotationDegrees != 0f) Modifier.rotate(rotationDegrees) else Modifier),
    )
}

@Composable
fun RoundedIconBadge(
    symbol: VariableSymbol,
    containerColor: Color,
    modifier: Modifier = Modifier,
    rotationDegrees: Float = 0f,
) {
    RoundedIconBadge(
        painter = rememberSymbolPainter(symbol = symbol, defaultSize = 22.dp),
        containerColor = containerColor,
        modifier = modifier,
        rotationDegrees = rotationDegrees,
    )
}

@Composable
fun RoundedIconBadge(
    painter: Painter,
    containerColor: Color,
    modifier: Modifier = Modifier,
    rotationDegrees: Float = 0f,
) {
    // 28dp rounded-rect container matching Xiaomi Settings ic_*_settings.xml;
    // layout slot height stays 24dp so single-line BasicComponent rows remain 56dp (24dp + 16dp*2);
    // 22dp symbol size compensates for Miuix Symbol internal padding so drawn glyph matches Xiaomi ~18-19dp.
    Box(
        modifier = modifier
            .padding(end = 8.dp)
            .size(width = 28.dp, height = 24.dp)
            .wrapContentSize(unbounded = true)
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(22.dp)
                .then(if (rotationDegrees != 0f) Modifier.rotate(rotationDegrees) else Modifier),
        )
    }
}

val InfoFill: VariableSymbol by lazy {
    VariableSymbol(
        name = "InfoFill",
        category = SymbolCategory.Core,
        encodedData = "lDI#=.!Sx/#l1~:RX&*NBV`U9~B#ua7!hWqR9~B#i-%^j1(!-^!!i-y]D0y3a!j1(!-^)1y3a!c%K1E=#!iDxQ8!b/'!.!O!Bj(!:!Qn'P9!Fy.[V`,s+~/!5h&~)!A3#P18|[#!1!A!P](~.!^C#PxK{s-88E5(TLuabRv]IE,~o9,<N1rM<(5M[[i*Ox#P*!+E_RR+`!Hu2,_!Duj7Ce4(PL{JWZB.f~A)KxPP}-T4>Uk=<.5PO#|/h73psj{84cQ)U9ZR32rM<(5Msgi*Ox#PC(ZBGkH.>#FZV``ti7{oSgA34c+T@!(FH'A!AQV-+E^%,82b4(D0t3)T+wME01+,glE3r!J&J>{JXZmxDT01aP]i'",
    )
}
