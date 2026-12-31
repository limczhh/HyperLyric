// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconLyricColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconLyricSourceColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconMediaCardColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconSettingsColor
import com.lidesheng.hyperlyric.ui.component.RoundedIconBadge
import com.lidesheng.hyperlyric.ui.navigation.Route
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.MoreCircleFill
import top.yukonga.miuix.kmp.icon.symbol.NotificationsStatusBar
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

fun LazyListScope.homePageSections(
    quote: String,
    isDateSpecificQuote: Boolean,
    hidePoetryCard: Boolean,
    onQuoteClick: () -> Unit,
    onQuoteLongPress: () -> Unit,
    lyricSourceLabel: String,
    lyricTypeLabel: String?,
    onLyricSourceClick: () -> Unit,
    onSuperIslandConfigClick: () -> Unit,
    onMediaCardConfigClick: () -> Unit,
    onSpecialFeaturesClick: () -> Unit,
    onAppSettingsClick: () -> Unit,
) {
    if (!hidePoetryCard) {
        item(key = "quote") {
            val sourceContainerColor = if (isDateSpecificQuote) {
                colorResource(R.color.quote_special_card_red)
            } else {
                MiuixTheme.colorScheme.surfaceContainer
            }
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
                    .navTransitionSource(
                        route = Route.Poetry,
                        cornerRadius = CardDefaults.CornerRadius,
                        containerColor = sourceContainerColor,
                        sourceKey = "home_quote",
                    ),
                colors = if (isDateSpecificQuote) {
                    CardDefaults.defaultColors(
                        color = sourceContainerColor,
                        contentColor = colorResource(R.color.quote_special_text_red),
                    )
                } else {
                    CardDefaults.defaultColors()
                },
                onClick = onQuoteClick,
                onLongPress = onQuoteLongPress,
            ) {
                Text(
                    text = quote,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = if (isDateSpecificQuote) {
                        colorResource(R.color.quote_special_text_red)
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    item(key = "basic_features_content_super_island") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(R.string.title_lyric_source),
                    startAction = { RoundedIconBadge(MiuixIcons.Symbol.CloudFill, HomeEntryIconLyricSourceColor) },
                    endActions = {
                        Text(
                            text = lyricSourceLabel,
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onLyricSourceClick,
                )
                ArrowPreference(
                    title = stringResource(R.string.title_lyric_settings),
                    startAction = { RoundedIconBadge(MiuixIcons.Symbol.Edit, HomeEntryIconLyricColor) },
                    endActions = {
                        if (lyricTypeLabel != null) {
                            Text(
                                text = lyricTypeLabel,
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        }
                    },
                    onClick = onSuperIslandConfigClick,
                )
                ArrowPreference(
                    title = stringResource(R.string.title_media_cards),
                    startAction = {
                        RoundedIconBadge(
                            MiuixIcons.Symbol.NotificationsStatusBar,
                            HomeEntryIconMediaCardColor,
                        )
                    },
                    onClick = onMediaCardConfigClick,
                )
            }
        }
    }

    item(key = "special_features_entry") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            ArrowPreference(
                title = stringResource(R.string.title_special_features),
                startAction = { RoundedIconBadge(MiuixIcons.Symbol.MoreCircleFill, HomeEntryIconSettingsColor) },
                onClick = onSpecialFeaturesClick,
            )
        }
    }

    item(key = "app_settings") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            ArrowPreference(
                title = stringResource(R.string.title_app_settings),
                summary = stringResource(R.string.summary_app_settings),
                startAction = { RoundedIconBadge(MiuixIcons.Symbol.SettingsFill, HomeEntryIconSettingsColor) },
                onClick = onAppSettingsClick,
            )
        }
    }
}
