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

// Copied from local miuix repo (miuix-icons-symbol/.../symbol/Font.kt).
val Font: VariableSymbol by lazy {
    VariableSymbol(
        name = "Font",
        category = SymbolCategory.Content,
        encodedData = "U9`gn6e@MH/o9`/o9`NA%o9`z`#o9`#`z`?f8Tf!}PB)(4.Rt3S!}o7{zgA)x3S!o%S9DPh!M'%~f!:'Z.-%A.<P|.,8P}x3d/s&}A?hB)~3&PE!E!^~M%+1'h7'D.MiBj^.H#&!7!4P!wur/&OXz9S&PJ4P9'p!bjCjfg%!:'Z.-%{3M~b)rdHh4%.4zQ**`[Z.M+A!Z.A<&:9'XgS!)*Nsq,1?cg-%Y93!I#9!J64S!B/!4@^SS)myRgV,1s*&,/G/8G!!v!G/n%5?E~R&W9,P)!5!F2j6jm4+?O0m0U-;7t-+t6Y9f!C.^~<(mu@<d/=[5~p%f9i#l6FRr8qgD&=!8#e@k]Ih60T5<[1~l):.+#R+>:T&&4G'3t:.(~a(wg(#U+d!0,Q9&PS&t3#P7'Gtr>xX?=71'P(~'4a]h*!eU%p?#P,P.%%)fPp%`!%-O`)!:_-;^#k>{oWk&BoP^(4PrQ@5gge!/#w<:>!IT.%&6ICtX-8bgRs8hxkQZ+4#F*rRz9T&XJ4P=.0P/%>Pn%W9S!o%H<aPz'G?ui!6]gX#f/k.8'rD(]n%)P4Pb(t[<(+P(#O+rgf%M7Ib9TsDb~9#},(#K+]gy#i6S!.%|3eP^(RJWhM+]g!!P%{6]iv3FPi'xKosN+'eAjS9&PI#A.%~X#g=uDZ'0S9jr8WxJQI.D#w->{7hd(cPL(g6Vg4&(eAjX9Ahs)o]H]Y-D~B:6&j+=%)1kD)#B.j9)##Bcg1%b?iTpKRs.+U{8<+6EK~XKq*s+~>!6#c,Tq3t@.]~]#6&r9n%S93!e!r%r9n%e6cgI#H.8#r,,~fQy-(e)jM7VmZQ0!/E3!%!OxePd(aP<(9Msg#)0&1<l/3Qa,gkp[g)1eDiN7)KkT~=,u^5PXHh2*us;+{YO/>.@~p!)'M53t:.mr4P<'HPi#-1z9R&{34iX4bxeSd@]]y-zujjeB>4ARy/3/H*;_!;#/+)JQ=.`!dS!IW[v&I_8<V9I!RQ]-imtSW9Q~y#R2iD3&7_#iJ0n?NUeNkso+tuDiH)b!f%o8Wx/RN<5Qo+&e@<V9txkQ2!0V>R'!M[S!M#/h<(,P|!Z#p/`/;..~G!Z#p/`/;.aGQ9b(KEM(jNBFG0m96%P7(y4SJ.k:l+MXQ9}'|UuPb(@P)#q(=%d6zro%.Bxh=.2ss&8F-EK#>!4#QY.pth|-m{;lG<cPMU_N2s5&`<8<o8YxZQ}/q0i7(p@hE'dEj'jNN:3,U[>Rv3'~LPA)^UHT6F_.5&Y<d;Z4~U>Upd*:o#W!.RO2*4z#",
    )
}
