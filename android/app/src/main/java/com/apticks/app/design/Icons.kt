package com.apticks.app.design

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

// SF Symbols are Apple's and can't ship on Android: each symbol the iOS
// app uses, as the nearest Material Rounded icon.
object Sym {
    val house = Icons.Rounded.Home
    val calendar = Icons.Outlined.CalendarMonth
    val calendarFill = Icons.Rounded.CalendarMonth
    val chart = Icons.Rounded.BarChart
    val person = Icons.Rounded.Person
    val arrowRight = Icons.AutoMirrored.Rounded.ArrowForward
    val arrowClockwise = Icons.Rounded.Refresh
    val bell = Icons.Rounded.Notifications
    val bellSlash = Icons.Rounded.NotificationsOff
    val bolt = Icons.Rounded.Bolt
    val building = Icons.Rounded.Apartment
    val columns = Icons.Rounded.AccountBalance
    val calendarClock = Icons.Rounded.EventAvailable
    val book = Icons.AutoMirrored.Rounded.MenuBook
    val check = Icons.Rounded.Check
    val checkCircle = Icons.Rounded.CheckCircle
    val checkShield = Icons.Rounded.GppGood
    val chevronLeft = Icons.Rounded.ChevronLeft
    val chevronRight = Icons.Rounded.ChevronRight
    val code = Icons.Rounded.Code
    val upDown = Icons.Rounded.UnfoldMore
    val circle = Icons.Rounded.Circle
    val clock = Icons.Rounded.Schedule
    val copy = Icons.Rounded.ContentCopy
    val smile = Icons.Outlined.Mood
    val smileFill = Icons.Rounded.Mood
    val flame = Icons.Rounded.LocalFireDepartment
    val hand = Icons.Rounded.PanTool
    val hourglass = Icons.Rounded.HourglassEmpty
    val link = Icons.Rounded.Link
    val lock = Icons.Rounded.Lock
    val lockOpen = Icons.Rounded.LockOpen
    val map = Icons.Rounded.Map
    val message = Icons.AutoMirrored.Rounded.Message
    val personAdd = Icons.Rounded.PersonAddAlt1
    val photo = Icons.Rounded.Image
    val play = Icons.Rounded.PlayArrow
    val question = Icons.Rounded.QuestionMark
    val questionCircle = Icons.Rounded.HelpOutline
    val scope = Icons.Rounded.TrackChanges
    val shield = Icons.Outlined.Shield
    val shieldFill = Icons.Rounded.Shield
    val share = Icons.Rounded.IosShare
    val star = Icons.Rounded.Star
    val trophy = Icons.Rounded.EmojiEvents
    val xmark = Icons.Rounded.Close
    val reaction = Icons.Rounded.AddReaction
    val gamepad = Icons.Rounded.SportsEsports
    val scissors = Icons.Rounded.ContentCut
    val people = Icons.Rounded.Groups
    val box = Icons.Rounded.Inventory2
    val globe = Icons.Rounded.Public
}

// Image(systemName:).font(.system(size:)): a symbol drawn at about the
// cap height of that font size, which Material's 24 grid reaches at 1.2x.
@Composable
fun SymbolIcon(icon: ImageVector, size: Float, tint: Color = LocalContentColor.current, modifier: Modifier = Modifier) {
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size((size * 1.2f).dp))
}
