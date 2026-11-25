package com.example.bpp_laundry.dashboard

import androidx.compose.ui.graphics.Color

enum class OrderStatus(
    val label: String,
    val background: Color,
    val content: Color,
) {
    Diterima(
        label = "Diterima",
        background = Color(0xFFDBEAFE),
        content = Color(0xFF1D4ED8),
    ),
    Diproses(
        label = "Diproses",
        background = Color(0xFFFEF3C7),
        content = Color(0xFFB45309),
    ),
    SiapDiambil(
        label = "Siap Diambil",
        background = Color(0xFFDCFCE7),
        content = Color(0xFF15803D),
    ),
    Diambil(
        label = "Diambil",
        background = Color(0xFFF3E8FF),
        content = Color(0xFF9C27B0),
    ),
    Diantar(
        label = "Diantar",
        background = Color(0xFFEDE9FE),
        content = Color(0xFF6D28D9),
    ),
    Dicuci(
        label = "Dicuci",
        background = Color(0xFFCCFBF1),
        content = Color(0xFF0F766E),
    ),
    Disetrika(
        label = "Disetrika",
        background = Color(0xFFFEF3C7),
        content = Color(0xFFB45309),
    ),
    Selesai(
        label = "Selesai",
        background = Color(0xFFE2E8F0),
        content = Color(0xFF334155),
    ),
}
