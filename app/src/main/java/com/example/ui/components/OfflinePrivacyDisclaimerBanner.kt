package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NotoSansDevanagariFamily
import com.example.ui.theme.PureWhite

/**
 * Compact bilingual (English + Nepali) top notice informing users that all data and backups
 * remain strictly offline on their own device (end-to-end local) and the app creator is not
 * responsible for future data loss or device issues.
 */
@Composable
fun OfflinePrivacyDisclaimerBanner(
    modifier: Modifier = Modifier,
    onDarkHeader: Boolean = false
) {
    val bgColor = if (onDarkHeader) {
        Color.Black.copy(alpha = 0.22f)
    } else {
        Color(0xFFFFF8E1)
    }
    val borderColor = if (onDarkHeader) {
        Color(0xFFFFE082).copy(alpha = 0.45f)
    } else {
        Color(0xFFF59E0B).copy(alpha = 0.42f)
    }
    val iconColor = if (onDarkHeader) Color(0xFFFFE082) else Color(0xFFB45309)
    val primaryTextColor = if (onDarkHeader) PureWhite.copy(alpha = 0.94f) else Color(0xFF78350F)
    val secondaryTextColor = if (onDarkHeader) PureWhite.copy(alpha = 0.88f) else Color(0xFF92400E)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_privacy_disclaimer_banner"),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(0.9.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "Offline Notice",
                tint = iconColor,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(15.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Notice: 100% offline end-to-end app. All data stays strictly on your phone — nothing is sent online and backups are offline. The app creator is not responsible for any future issues or data loss.",
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = primaryTextColor
                )
                Text(
                    text = "सूचना: यो १००% अफलाइन एप हो। तपाईंको सबै डाटा मोबाइलमै रहन्छ, अनलाइनमा जाँदैन र ब्याकअप पनि अफलाइन नै हुन्छ। भविष्यमा कुनै समस्या वा डाटा हराएमा एप बनाउने व्यक्ति जिम्मेवार हुने छैन।",
                    fontFamily = NotoSansDevanagariFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = secondaryTextColor
                )
            }
        }
    }
}
