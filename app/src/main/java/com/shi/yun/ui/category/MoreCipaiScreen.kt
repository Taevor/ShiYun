package com.shi.yun.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shi.yun.ui.detail.BackArrowIcon
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme
import com.shi.yun.ui.theme.ThemeVisualSpecs

/**
 * 分类页“更多词牌”占位页面
 */
@Composable
fun MoreCipaiScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeFont = LocalAppFontFamily.current
    val appTheme = LocalAppTheme.current
    val isDark = appTheme.themeId.isDark
    val cardBg = appTheme.customTokens.resolvedCardBackground(isDark)
    val cardBorder = appTheme.customTokens.resolvedCardBorder(isDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
            ) {
                BackArrowIcon(tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = "更多词牌",
                fontFamily = activeFont,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_HOME_CARD))
                    .background(cardBg)
                    .border(
                        ThemeVisualSpecs.BORDER_WIDTH_CARD,
                        cardBorder,
                        RoundedCornerShape(ThemeVisualSpecs.CORNER_RADIUS_HOME_CARD),
                    )
                    .padding(horizontal = 32.dp, vertical = 28.dp),
            ) {
                Text(
                    text = "更多词牌开发中",
                    fontFamily = activeFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "词牌全集检索功能敬请期待",
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
