// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0

package io.github.suqi8.coui.kmp.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.icon.dualtone.About
import io.github.suqi8.coui.kmp.icon.dualtone.Account
import io.github.suqi8.coui.kmp.icon.dualtone.AppUpdate
import io.github.suqi8.coui.kmp.icon.dualtone.Appearance
import io.github.suqi8.coui.kmp.icon.dualtone.Bangumi
import io.github.suqi8.coui.kmp.icon.dualtone.BrowseList
import io.github.suqi8.coui.kmp.icon.dualtone.Coin
import io.github.suqi8.coui.kmp.icon.dualtone.Device
import io.github.suqi8.coui.kmp.icon.dualtone.Dislike
import io.github.suqi8.coui.kmp.icon.dualtone.Downloads
import io.github.suqi8.coui.kmp.icon.dualtone.Drafts
import io.github.suqi8.coui.kmp.icon.dualtone.Favorites
import io.github.suqi8.coui.kmp.icon.dualtone.FeedHome
import io.github.suqi8.coui.kmp.icon.dualtone.FloatingWindowActive
import io.github.suqi8.coui.kmp.icon.dualtone.FollowShield
import io.github.suqi8.coui.kmp.icon.dualtone.Following
import io.github.suqi8.coui.kmp.icon.dualtone.History
import io.github.suqi8.coui.kmp.icon.dualtone.InteractionSliders
import io.github.suqi8.coui.kmp.icon.dualtone.Like
import io.github.suqi8.coui.kmp.icon.dualtone.Logout
import io.github.suqi8.coui.kmp.icon.dualtone.Message
import io.github.suqi8.coui.kmp.icon.dualtone.MyLikes
import io.github.suqi8.coui.kmp.icon.dualtone.Nearby
import io.github.suqi8.coui.kmp.icon.dualtone.ReadLater
import io.github.suqi8.coui.kmp.icon.dualtone.ReceivedComments
import io.github.suqi8.coui.kmp.icon.dualtone.ReceivedLikes
import io.github.suqi8.coui.kmp.icon.dualtone.SentComments
import io.github.suqi8.coui.kmp.icon.dualtone.SettingsGear
import io.github.suqi8.coui.kmp.icon.dualtone.Star
import io.github.suqi8.coui.kmp.icon.dualtone.Statuses
import io.github.suqi8.coui.kmp.icon.dualtone.SwitchAccount
import io.github.suqi8.coui.kmp.icon.dualtone.Topic
import io.github.suqi8.coui.kmp.icon.dualtone.UpdateCircle
import io.github.suqi8.coui.kmp.icon.dualtone.WatchLater
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Alarm
import io.github.suqi8.coui.kmp.icon.extended.Album
import io.github.suqi8.coui.kmp.icon.extended.All
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Blocklist
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.icon.extended.ChevronForward
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Contacts
import io.github.suqi8.coui.kmp.icon.extended.ContactsCircle
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Download as ExtendedDownload
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Email
import io.github.suqi8.coui.kmp.icon.extended.ExpandLess
import io.github.suqi8.coui.kmp.icon.extended.ExpandMore
import io.github.suqi8.coui.kmp.icon.extended.Favorites
import io.github.suqi8.coui.kmp.icon.extended.FileDownloads
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.Help
import io.github.suqi8.coui.kmp.icon.extended.Hide
import io.github.suqi8.coui.kmp.icon.extended.Image as ExtendedImage
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Layers
import io.github.suqi8.coui.kmp.icon.extended.Link
import io.github.suqi8.coui.kmp.icon.extended.Location as ExtendedLocation
import io.github.suqi8.coui.kmp.icon.extended.Lock
import io.github.suqi8.coui.kmp.icon.extended.Messages as ExtendedMessages
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Music
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.NotesFill
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Phone
import io.github.suqi8.coui.kmp.icon.extended.Photos
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Playlist
import io.github.suqi8.coui.kmp.icon.extended.Promotions
import io.github.suqi8.coui.kmp.icon.extended.Recent
import io.github.suqi8.coui.kmp.icon.extended.RecordingTape
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.RemoveContact
import io.github.suqi8.coui.kmp.icon.extended.Rename
import io.github.suqi8.coui.kmp.icon.extended.Reply
import io.github.suqi8.coui.kmp.icon.extended.ReplyAll
import io.github.suqi8.coui.kmp.icon.extended.Report
import io.github.suqi8.coui.kmp.icon.extended.RotateLeft
import io.github.suqi8.coui.kmp.icon.extended.ScreenMirroring
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.SelectAll
import io.github.suqi8.coui.kmp.icon.extended.Send
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.Share as ExtendedShare
import io.github.suqi8.coui.kmp.icon.extended.Show
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.icon.extended.Stopwatch
import io.github.suqi8.coui.kmp.icon.extended.Store
import io.github.suqi8.coui.kmp.icon.extended.Timer
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.icon.extended.Unlock
import io.github.suqi8.coui.kmp.icon.extended.Update as ExtendedUpdate
import io.github.suqi8.coui.kmp.icon.extended.UploadCloud
import io.github.suqi8.coui.kmp.icon.line.AccountCircle
import io.github.suqi8.coui.kmp.icon.line.ActionStar
import io.github.suqi8.coui.kmp.icon.line.AlternateEmail
import io.github.suqi8.coui.kmp.icon.line.ArrowDown
import io.github.suqi8.coui.kmp.icon.line.ArrowUp
import io.github.suqi8.coui.kmp.icon.line.At
import io.github.suqi8.coui.kmp.icon.line.Bell
import io.github.suqi8.coui.kmp.icon.line.Block
import io.github.suqi8.coui.kmp.icon.line.Bookmark
import io.github.suqi8.coui.kmp.icon.line.ChatBubble
import io.github.suqi8.coui.kmp.icon.line.Check
import io.github.suqi8.coui.kmp.icon.line.ChevronDown
import io.github.suqi8.coui.kmp.icon.line.CloseFullscreen
import io.github.suqi8.coui.kmp.icon.line.Cloud
import io.github.suqi8.coui.kmp.icon.line.Coin as LineCoin
import io.github.suqi8.coui.kmp.icon.line.CollapseFullscreen
import io.github.suqi8.coui.kmp.icon.line.Comment
import io.github.suqi8.coui.kmp.icon.line.DanmakuStat
import io.github.suqi8.coui.kmp.icon.line.Dislike as LineDislike
import io.github.suqi8.coui.kmp.icon.line.Download
import io.github.suqi8.coui.kmp.icon.line.Emoji
import io.github.suqi8.coui.kmp.icon.line.EmojiMood
import io.github.suqi8.coui.kmp.icon.line.ExpandFullscreen
import io.github.suqi8.coui.kmp.icon.line.Feed as LineFeed
import io.github.suqi8.coui.kmp.icon.line.FloatingWindow
import io.github.suqi8.coui.kmp.icon.line.Follow
import io.github.suqi8.coui.kmp.icon.line.Fullscreen
import io.github.suqi8.coui.kmp.icon.line.FullscreenExit
import io.github.suqi8.coui.kmp.icon.line.Globe
import io.github.suqi8.coui.kmp.icon.line.Heart
import io.github.suqi8.coui.kmp.icon.line.History as LineHistory
import io.github.suqi8.coui.kmp.icon.line.Image
import io.github.suqi8.coui.kmp.icon.line.Like as LineLike
import io.github.suqi8.coui.kmp.icon.line.Location
import io.github.suqi8.coui.kmp.icon.line.Mail
import io.github.suqi8.coui.kmp.icon.line.MaterialHome as LineMaterialHome
import io.github.suqi8.coui.kmp.icon.line.MaterialPerson as LineMaterialPerson
import io.github.suqi8.coui.kmp.icon.line.MaterialThumbUp as LineMaterialThumbUp
import io.github.suqi8.coui.kmp.icon.line.Messages as LineMessages
import io.github.suqi8.coui.kmp.icon.line.NavDynamic as LineNavDynamic
import io.github.suqi8.coui.kmp.icon.line.NavFollow as LineNavFollow
import io.github.suqi8.coui.kmp.icon.line.NavHome as LineNavHome
import io.github.suqi8.coui.kmp.icon.line.NavMe as LineNavMe
import io.github.suqi8.coui.kmp.icon.line.OpenInBrowser
import io.github.suqi8.coui.kmp.icon.line.OpenInFull
import io.github.suqi8.coui.kmp.icon.line.PhoneModel
import io.github.suqi8.coui.kmp.icon.line.PictureInPicture
import io.github.suqi8.coui.kmp.icon.line.Pip
import io.github.suqi8.coui.kmp.icon.line.Poll
import io.github.suqi8.coui.kmp.icon.line.Profile as LineProfile
import io.github.suqi8.coui.kmp.icon.line.Repost
import io.github.suqi8.coui.kmp.icon.line.SearchGridLayout
import io.github.suqi8.coui.kmp.icon.line.SearchListLayout
import io.github.suqi8.coui.kmp.icon.line.Share
import io.github.suqi8.coui.kmp.icon.line.Smartphone
import io.github.suqi8.coui.kmp.icon.line.Star as LineStar
import io.github.suqi8.coui.kmp.icon.line.StatsFloatingWindow
import io.github.suqi8.coui.kmp.icon.line.SuperTopic
import io.github.suqi8.coui.kmp.icon.line.Tag
import io.github.suqi8.coui.kmp.icon.line.ThumbUp
import io.github.suqi8.coui.kmp.icon.line.TopBarAudioOnly
import io.github.suqi8.coui.kmp.icon.line.TopBarAutoPlay
import io.github.suqi8.coui.kmp.icon.line.TopBarAutoPlayOff
import io.github.suqi8.coui.kmp.icon.line.TopBarBack
import io.github.suqi8.coui.kmp.icon.line.TopBarCast
import io.github.suqi8.coui.kmp.icon.line.TopBarHome
import io.github.suqi8.coui.kmp.icon.line.TopBarMore
import io.github.suqi8.coui.kmp.icon.line.TopBarPip
import io.github.suqi8.coui.kmp.icon.line.TopBarShare
import io.github.suqi8.coui.kmp.icon.line.TopBarSleepTimer
import io.github.suqi8.coui.kmp.icon.line.TopBarSponsor
import io.github.suqi8.coui.kmp.icon.line.TopBarStats
import io.github.suqi8.coui.kmp.icon.line.TopBarWatchLater
import io.github.suqi8.coui.kmp.icon.line.Topic as LineTopic
import io.github.suqi8.coui.kmp.icon.line.Tune
import io.github.suqi8.coui.kmp.icon.line.Unfollow
import io.github.suqi8.coui.kmp.icon.line.Update
import io.github.suqi8.coui.kmp.icon.line.VideoCamera
import io.github.suqi8.coui.kmp.icon.line.VolumeOff
import io.github.suqi8.coui.kmp.icon.line.VolumeOn
import io.github.suqi8.coui.kmp.icon.line.WatchLater as LineWatchLater
import io.github.suqi8.coui.kmp.icon.line.WebRefresh
import io.github.suqi8.coui.kmp.icon.line.Weibo
import io.github.suqi8.coui.kmp.icon.line.WriteComment
import io.github.suqi8.coui.kmp.icon.solid.BookmarkFill
import io.github.suqi8.coui.kmp.icon.solid.Brightness
import io.github.suqi8.coui.kmp.icon.solid.CloudFill
import io.github.suqi8.coui.kmp.icon.solid.Feed as SolidFeed
import io.github.suqi8.coui.kmp.icon.solid.HeartFill
import io.github.suqi8.coui.kmp.icon.solid.Keyboard
import io.github.suqi8.coui.kmp.icon.solid.LivePhoto
import io.github.suqi8.coui.kmp.icon.solid.MaterialHome as SolidMaterialHome
import io.github.suqi8.coui.kmp.icon.solid.MaterialPerson as SolidMaterialPerson
import io.github.suqi8.coui.kmp.icon.solid.MaterialStar
import io.github.suqi8.coui.kmp.icon.solid.MaterialThumbUp as SolidMaterialThumbUp
import io.github.suqi8.coui.kmp.icon.solid.Messages as SolidMessages
import io.github.suqi8.coui.kmp.icon.solid.NavDynamic as SolidNavDynamic
import io.github.suqi8.coui.kmp.icon.solid.NavFollow as SolidNavFollow
import io.github.suqi8.coui.kmp.icon.solid.NavHome as SolidNavHome
import io.github.suqi8.coui.kmp.icon.solid.NavMe as SolidNavMe
import io.github.suqi8.coui.kmp.icon.solid.NotificationBubble
import io.github.suqi8.coui.kmp.icon.solid.Profile as SolidProfile
import io.github.suqi8.coui.kmp.icon.solid.ReplyCurve
import io.github.suqi8.coui.kmp.icon.solid.SkipSegment
import io.github.suqi8.coui.kmp.icon.solid.StarFill
import io.github.suqi8.coui.kmp.icon.solid.ThumbUp as SolidThumbUp
import io.github.suqi8.coui.kmp.icon.solid.Volume
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class COUIIconsCollectionsTest {

    @Test
    fun dualToneIconsBuildWithValidGeometry() {
        val icons: List<ImageVector> = listOf(
            COUIIcons.DualTone.Account,
            COUIIcons.DualTone.Appearance,
            COUIIcons.DualTone.BrowseList,
            COUIIcons.DualTone.FollowShield,
            COUIIcons.DualTone.InteractionSliders,
            COUIIcons.DualTone.AppUpdate,
            COUIIcons.DualTone.Device,
            COUIIcons.DualTone.About,
            COUIIcons.DualTone.Statuses,
            COUIIcons.DualTone.Favorites,
            COUIIcons.DualTone.MyLikes,
            COUIIcons.DualTone.ReceivedLikes,
            COUIIcons.DualTone.ReceivedComments,
            COUIIcons.DualTone.SentComments,
            COUIIcons.DualTone.Drafts,
            COUIIcons.DualTone.History,
            COUIIcons.DualTone.Topic,
            COUIIcons.DualTone.Nearby,
            COUIIcons.DualTone.FeedHome,
            COUIIcons.DualTone.UpdateCircle,
            COUIIcons.DualTone.ReadLater,
            COUIIcons.DualTone.SettingsGear,
            COUIIcons.DualTone.Message,
            COUIIcons.DualTone.WatchLater,
            COUIIcons.DualTone.Downloads,
            COUIIcons.DualTone.Bangumi,
            COUIIcons.DualTone.Following,
            COUIIcons.DualTone.SwitchAccount,
            COUIIcons.DualTone.Logout,
            COUIIcons.DualTone.Star,
            COUIIcons.DualTone.Coin,
            COUIIcons.DualTone.Like,
            COUIIcons.DualTone.Dislike,
            COUIIcons.DualTone.FloatingWindowActive,
        )
        assertEquals(34, icons.size)
        assertUniqueValidVectors(icons, expectedPrefix = "DualTone.")
        icons.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth, icon.name)
            assertEquals(24.dp, icon.defaultHeight, icon.name)
            assertTrue(icon.root.size >= 2, "${icon.name} should have at least 2 dual-tone layers")
        }
    }

    @Test
    fun lineIconsBuildWithValidGeometry() {
        val icons: List<ImageVector> = listOf(
            COUIIcons.Line.LineNavHome,
            COUIIcons.Line.LineNavFollow,
            COUIIcons.Line.LineNavDynamic,
            COUIIcons.Line.LineNavMe,
            COUIIcons.Line.LineFeed,
            COUIIcons.Line.LineMessages,
            COUIIcons.Line.LineProfile,
            COUIIcons.Line.ActionStar,
            COUIIcons.Line.LineCoin,
            COUIIcons.Line.LineWatchLater,
            COUIIcons.Line.Download,
            COUIIcons.Line.Share,
            COUIIcons.Line.StatsFloatingWindow,
            COUIIcons.Line.LineLike,
            COUIIcons.Line.LineDislike,
            COUIIcons.Line.WebRefresh,
            COUIIcons.Line.OpenInBrowser,
            COUIIcons.Line.SearchGridLayout,
            COUIIcons.Line.SearchListLayout,
            COUIIcons.Line.Repost,
            COUIIcons.Line.Comment,
            COUIIcons.Line.Heart,
            COUIIcons.Line.LineStar,
            COUIIcons.Line.Emoji,
            COUIIcons.Line.At,
            COUIIcons.Line.LineTopic,
            COUIIcons.Line.SuperTopic,
            COUIIcons.Line.VideoCamera,
            COUIIcons.Line.Poll,
            COUIIcons.Line.Check,
            COUIIcons.Line.Globe,
            COUIIcons.Line.ArrowUp,
            COUIIcons.Line.ArrowDown,
            COUIIcons.Line.ChevronDown,
            COUIIcons.Line.ThumbUp,
            COUIIcons.Line.WriteComment,
            COUIIcons.Line.LineHistory,
            COUIIcons.Line.Location,
            COUIIcons.Line.Tune,
            COUIIcons.Line.Update,
            COUIIcons.Line.Image,
            COUIIcons.Line.Weibo,
            COUIIcons.Line.VolumeOn,
            COUIIcons.Line.VolumeOff,
            COUIIcons.Line.Follow,
            COUIIcons.Line.Unfollow,
            COUIIcons.Line.FloatingWindow,
            COUIIcons.Line.PictureInPicture,
            COUIIcons.Line.ExpandFullscreen,
            COUIIcons.Line.Block,
            COUIIcons.Line.Bookmark,
            COUIIcons.Line.Cloud,
            COUIIcons.Line.TopBarBack,
            COUIIcons.Line.TopBarHome,
            COUIIcons.Line.TopBarWatchLater,
            COUIIcons.Line.TopBarCast,
            COUIIcons.Line.TopBarShare,
            COUIIcons.Line.TopBarAudioOnly,
            COUIIcons.Line.TopBarPip,
            COUIIcons.Line.TopBarStats,
            COUIIcons.Line.TopBarSponsor,
            COUIIcons.Line.TopBarSleepTimer,
            COUIIcons.Line.TopBarAutoPlay,
            COUIIcons.Line.TopBarAutoPlayOff,
            COUIIcons.Line.TopBarMore,
            COUIIcons.Line.LineMaterialThumbUp,
            COUIIcons.Line.ChatBubble,
            COUIIcons.Line.Smartphone,
            COUIIcons.Line.EmojiMood,
            COUIIcons.Line.LineMaterialHome,
            COUIIcons.Line.LineMaterialPerson,
            COUIIcons.Line.Tag,
            COUIIcons.Line.AlternateEmail,
            COUIIcons.Line.OpenInFull,
            COUIIcons.Line.CloseFullscreen,
            COUIIcons.Line.Pip,
            COUIIcons.Line.Bell,
            COUIIcons.Line.Mail,
            COUIIcons.Line.DanmakuStat,
            COUIIcons.Line.Fullscreen,
            COUIIcons.Line.FullscreenExit,
            COUIIcons.Line.AccountCircle,
            COUIIcons.Line.CollapseFullscreen,
            COUIIcons.Line.PhoneModel,
        )
        assertEquals(84, icons.size)
        assertUniqueValidVectors(icons, expectedPrefix = "Line.")
        icons.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth, icon.name)
            assertEquals(24.dp, icon.defaultHeight, icon.name)
        }
    }

    @Test
    fun solidIconsBuildWithValidGeometry() {
        val icons: List<ImageVector> = listOf(
            COUIIcons.Solid.SolidNavHome,
            COUIIcons.Solid.SolidNavFollow,
            COUIIcons.Solid.SolidNavDynamic,
            COUIIcons.Solid.SolidNavMe,
            COUIIcons.Solid.SolidFeed,
            COUIIcons.Solid.SolidMessages,
            COUIIcons.Solid.SolidProfile,
            COUIIcons.Solid.HeartFill,
            COUIIcons.Solid.StarFill,
            COUIIcons.Solid.CloudFill,
            COUIIcons.Solid.BookmarkFill,
            COUIIcons.Solid.SolidMaterialThumbUp,
            COUIIcons.Solid.Keyboard,
            COUIIcons.Solid.SolidMaterialHome,
            COUIIcons.Solid.SolidMaterialPerson,
            COUIIcons.Solid.MaterialStar,
            COUIIcons.Solid.LivePhoto,
            COUIIcons.Solid.NotificationBubble,
            COUIIcons.Solid.ReplyCurve,
            COUIIcons.Solid.SkipSegment,
            COUIIcons.Solid.Brightness,
            COUIIcons.Solid.Volume,
            COUIIcons.Solid.SolidThumbUp,
        )
        assertEquals(23, icons.size)
        assertUniqueValidVectors(icons, expectedPrefix = "Solid.")
        assertEquals(19.dp, COUIIcons.Solid.LivePhoto.defaultWidth)
        assertEquals(18.dp, COUIIcons.Solid.LivePhoto.defaultHeight)
        icons.filterNot { it === COUIIcons.Solid.LivePhoto }.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth, icon.name)
            assertEquals(24.dp, icon.defaultHeight, icon.name)
        }
    }

    @Test
    fun unifiedExtendedIconsBuildWith24dpViewport() {
        val icons: List<ImageVector> = listOf(
            COUIIcons.Add,
            COUIIcons.Alarm,
            COUIIcons.All,
            COUIIcons.Blocklist,
            COUIIcons.ChevronBackward,
            COUIIcons.ChevronForward,
            COUIIcons.Close,
            COUIIcons.Community,
            COUIIcons.Contacts,
            COUIIcons.ContactsCircle,
            COUIIcons.Copy,
            COUIIcons.Delete,
            COUIIcons.ExtendedDownload,
            COUIIcons.Edit,
            COUIIcons.Email,
            COUIIcons.Favorites,
            COUIIcons.FileDownloads,
            COUIIcons.Filter,
            COUIIcons.Folder,
            COUIIcons.GridView,
            COUIIcons.Hide,
            COUIIcons.Info,
            COUIIcons.Link,
            COUIIcons.Lock,
            COUIIcons.More,
            COUIIcons.Notes,
            COUIIcons.NotesFill,
            COUIIcons.Ok,
            COUIIcons.Phone,
            COUIIcons.Photos,
            COUIIcons.Play,
            COUIIcons.Refresh,
            COUIIcons.RemoveContact,
            COUIIcons.Reply,
            COUIIcons.Search,
            COUIIcons.Send,
            COUIIcons.Settings,
            COUIIcons.Show,
            COUIIcons.Sort,
            COUIIcons.Stopwatch,
            COUIIcons.Store,
            COUIIcons.ExtendedUpdate,
            COUIIcons.UploadCloud,
            COUIIcons.Back,
            COUIIcons.Forward,
            COUIIcons.ExpandMore,
            COUIIcons.ExpandLess,
            COUIIcons.ExtendedShare,
            COUIIcons.Help,
            COUIIcons.Pause,
            COUIIcons.Undo,
            COUIIcons.Unlock,
            COUIIcons.Album,
            COUIIcons.Music,
            COUIIcons.Playlist,
            COUIIcons.Timer,
            COUIIcons.RecordingTape,
            COUIIcons.ScreenMirroring,
            COUIIcons.SelectAll,
            COUIIcons.ExtendedImage,
            COUIIcons.Layers,
            COUIIcons.ExtendedLocation,
            COUIIcons.ExtendedMessages,
            COUIIcons.Promotions,
            COUIIcons.Recent,
            COUIIcons.Rename,
            COUIIcons.ReplyAll,
            COUIIcons.Report,
            COUIIcons.RotateLeft,
        )
        assertEquals(69, icons.size)
        assertUniqueValidVectors(icons, expectedPrefix = "")
        icons.forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth, icon.name)
            assertEquals(24.dp, icon.defaultHeight, icon.name)
            assertEquals(24f, icon.viewportWidth, icon.name)
            assertEquals(24f, icon.viewportHeight, icon.name)
        }
        val directional = listOf(
            COUIIcons.ChevronBackward,
            COUIIcons.ChevronForward,
            COUIIcons.Back,
            COUIIcons.Forward,
            COUIIcons.Reply,
            COUIIcons.ReplyAll,
            COUIIcons.Send,
            COUIIcons.Undo,
        )
        directional.forEach { icon ->
            assertTrue(icon.autoMirror, "${icon.name} should have autoMirror = true")
        }
    }

    @Test
    fun semanticIconTintAndStyleValuesMatchColorOS17Palette() {
        assertEquals(6, COUISemanticIconTint.entries.size)
        assertEquals(Color(0xFF00BD13), COUISemanticIconTint.Green.resolve(dark = false))
        assertEquals(Color(0xFF24B232), COUISemanticIconTint.Green.resolve(dark = true))
        assertEquals(Color(0xFF0080FF), COUISemanticIconTint.Blue.resolve(dark = false))
        assertEquals(Color(0xFF1A8CFF), COUISemanticIconTint.Blue.resolve(dark = true))
        assertEquals(Color(0xFFFF7700), COUISemanticIconTint.Orange.resolve(dark = false))
        assertEquals(Color(0xFFF08222), COUISemanticIconTint.Orange.resolve(dark = true))
        assertEquals(Color(0xFFFFB200), COUISemanticIconTint.Yellow.resolve(dark = false))
        assertEquals(Color(0xFFE5A100), COUISemanticIconTint.Yellow.resolve(dark = true))
        assertEquals(Color(0xFFEB3B2F), COUISemanticIconTint.Red.resolve(dark = false))
        assertEquals(Color(0xFFEB493D), COUISemanticIconTint.Red.resolve(dark = true))
        assertEquals(Color(0xFF5C6066), COUISemanticIconTint.Neutral.resolve(dark = false))
        assertEquals(Color(0xFF9EA4AD), COUISemanticIconTint.Neutral.resolve(dark = true))

        assertEquals(
            listOf(
                COUISemanticIconStyle.Colorful,
                COUISemanticIconStyle.Monochrome,
                COUISemanticIconStyle.Accent,
            ),
            COUISemanticIconStyle.entries,
        )
    }

    private fun assertUniqueValidVectors(
        icons: List<ImageVector>,
        expectedPrefix: String,
    ) {
        val names = icons.map { it.name }
        assertEquals(names.size, names.toSet().size, "Duplicate icon names found: $names")
        icons.forEach { icon ->
            assertTrue(icon.name.startsWith(expectedPrefix), "Expected prefix $expectedPrefix for ${icon.name}")
            assertTrue(icon.defaultWidth > 0.dp, "${icon.name} width must be > 0")
            assertTrue(icon.defaultHeight > 0.dp, "${icon.name} height must be > 0")
            assertTrue(icon.viewportWidth > 0f, "${icon.name} viewportWidth must be > 0")
            assertTrue(icon.viewportHeight > 0f, "${icon.name} viewportHeight must be > 0")
            assertTrue(icon.root.size > 0, "${icon.name} root must contain at least one node")
        }
    }
}
