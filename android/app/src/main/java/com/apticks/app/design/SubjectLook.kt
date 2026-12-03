package com.apticks.app.design

import androidx.compose.ui.graphics.Color
import com.apticks.app.domain.Subject

// Each subject's colours (SubjectLook in SubjectRatingTiles.swift).
data class SubjectLook(
    val glyph: String,
    val fill: Color,   // the subject's colour
    val edge: Color,   // its border
    val tint: Color,   // a dark tint of it, for row backgrounds
    val strong: Color, // a darker edge for rows
    val pop: Color,    // its sticker shadow
) {
    companion object {
        fun of(s: Subject) = when (s) {
            Subject.Aptitude -> SubjectLook("Σ", Theme.lime, Theme.limeEdge, Theme.limeTint, hex("3d4a14"), Theme.limePop)
            Subject.Coding -> SubjectLook("</>", Theme.violet, hex("8676e6"), Theme.violetTint, Theme.violetStrong, hex("4b3fa6"))
            Subject.English -> SubjectLook("Aa", Theme.orange, hex("d4683a"), Theme.orangeTint, hex("5a3420"), hex("9c4a1f"))
            Subject.Gk -> SubjectLook("?", Theme.sky, Theme.skyEdge, Theme.skyTint, Theme.skyStrong, Theme.skyPop)
        }
    }
}
