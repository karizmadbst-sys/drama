package com.example.core.i18n

import androidx.compose.ui.unit.LayoutDirection

enum class AppLanguage(
  val code: String,
  val nativeLabel: String,
  val secondaryLabel: String,
  val layoutDirection: LayoutDirection,
) {
  DARIJA(
    code = "ary",
    nativeLabel = "الدارجة المغربية",
    secondaryLabel = "Darija Marocaine",
    layoutDirection = LayoutDirection.Rtl,
  ),
  ARABIC(
    code = "ar",
    nativeLabel = "العربية الفصحى",
    secondaryLabel = "Arabe Standard",
    layoutDirection = LayoutDirection.Rtl,
  ),
  FRENCH(
    code = "fr",
    nativeLabel = "Français",
    secondaryLabel = "الفرنسية",
    layoutDirection = LayoutDirection.Ltr,
  );

  val isRtl: Boolean
    get() = layoutDirection == LayoutDirection.Rtl

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code == code } ?: DARIJA
  }
}
