package com.aistorystudio.app.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aistorystudio.app.R

val CinzelDisplayFont = FontFamily(
    Font(R.font.cinzel, weight = FontWeight.Normal),
    Font(R.font.cinzel, weight = FontWeight.SemiBold),
    Font(R.font.cinzel, weight = FontWeight.Bold)
)

val MyanmarBodyFont = FontFamily(
    Font(R.font.noto_sans_myanmar, weight = FontWeight.Normal),
    Font(R.font.noto_sans_myanmar, weight = FontWeight.Medium),
    Font(R.font.noto_sans_myanmar, weight = FontWeight.Bold)
)

val StudioSansFont = FontFamily(
    Font(R.font.plus_jakarta_sans, weight = FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, weight = FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, weight = FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, weight = FontWeight.Bold)
)

val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = CinzelDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 1.6.sp,
        color = StudioColors.PrimaryGold
    ),
    headlineMedium = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        color = StudioColors.PrimaryText
    ),
    titleLarge = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        color = StudioColors.PrimaryText
    ),
    titleMedium = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = StudioColors.PrimaryText
    ),
    bodyLarge = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        color = StudioColors.PrimaryText
    ),
    bodyMedium = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = StudioColors.SecondaryText
    ),
    labelLarge = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = StudioColors.PrimaryText
    ),
    labelSmall = TextStyle(
        fontFamily = MyanmarBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = StudioColors.SecondaryText
    )
)
