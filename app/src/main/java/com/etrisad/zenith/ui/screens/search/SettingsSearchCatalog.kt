package com.etrisad.zenith.ui.screens.search

import com.etrisad.zenith.i18n.AppStrings
import com.etrisad.zenith.i18n.BaseStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.navigation.Screen

object SettingsSearchCatalog {

    val defaultSuggestions: List<SearchSuggestion> = listOf(
        SearchSuggestion(
            query = "stop endless reels and shorts",
            label = "Stop endless reels & shorts",
            isDescriptive = true,
            icon = ZenithIcons.SwapVert
        ),
        SearchSuggestion(
            query = "prevent uninstalling zenith",
            label = "Prevent uninstalling Zenith",
            isDescriptive = true,
            icon = ZenithIcons.AdminPanelSettings
        ),
        SearchSuggestion(
            query = "pause music when app blocked",
            label = "Pause music when blocked",
            isDescriptive = true,
            icon = ZenithIcons.MusicNote
        ),
        SearchSuggestion(
            query = "challenge before opening apps",
            label = "Challenge before opening apps",
            isDescriptive = true,
            icon = ZenithIcons.PauseCircle
        ),
        SearchSuggestion(
            query = "mindful gateway",
            label = "Mindful Gateway",
            isDescriptive = false,
            icon = ZenithIcons.AutoFixHigh
        ),
        SearchSuggestion(
            query = "rest eyes every 20 minutes",
            label = "Rest eyes every 20 min",
            isDescriptive = true,
            icon = ZenithIcons.RemoveRedEye
        ),
        SearchSuggestion(
            query = "block adult websites",
            label = "Block adult websites",
            isDescriptive = false,
            icon = ZenithIcons.Language
        ),
        SearchSuggestion(
            query = "floating nav bar",
            label = "Floating Tab Bar",
            isDescriptive = false,
            icon = ZenithIcons.Flaky
        )
    )

    fun build(strings: AppStrings, includeDeveloper: Boolean = false): List<SearchableFeature> {
        val F = StringKey.Features
        val G = StringKey.General
        val A = StringKey.Appearance
        val P = StringKey.Privacy
        val H = StringKey.Hub
        val B = StringKey.Bedtime

        val items = listOf(
            // ========================
            // CORE FEATURES & TOOLS
            // ========================
            SearchableFeature(
                id = "mindful_gateway",
                title = strings.t(F.mindfulGateway),
                subtitle = strings.t(F.mindfulGatewayDesc),
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.appContentShields)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.AutoFixHigh,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("protection")),
                keywords = listOf(
                    "gateway", "mindful", "session", "time", "pick", "choose", "ask",
                    "prompt", "gate", "limit", "defaults", "exclude", "skip", "exempt",
                    "whitelist", "gerbang", "sesi", "kecualikan"
                ),
                intents = listOf(
                    "Ask me how long I want to use an app before opening it",
                    "Set a short intentional session limit when opening distracting apps",
                    "Configure Mindful Gateway defaults like max uses and strict mode",
                    "Exclude specific apps from Mindful Gateway"
                ),
                concepts = setOf("block", "pause", "overlay")
            ),
            SearchableFeature(
                id = "reels_shield",
                title = strings.t(F.reelsShield),
                subtitle = "Block or limit short-form videos like Reels, Shorts, and TikTok",
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.appContentShields)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.SwapVert,
                destination = SearchDestination.Route(Screen.ReelsShield.createRoute()),
                keywords = listOf(
                    "reels", "shorts", "tiktok", "instagram", "youtube", "scroll",
                    "doomscroll", "video", "swipe", "feed", "block", "pendek", "gulir"
                ),
                intents = listOf(
                    "Stop endless scrolling on Instagram Reels, YouTube Shorts, and TikTok",
                    "Limit how many short videos I can watch each day",
                    "Block short-form video feeds while keeping the rest of the app usable"
                ),
                concepts = setOf("block", "short_video")
            ),
            SearchableFeature(
                id = "redirect_shield",
                title = strings.t(F.redirectShield),
                subtitle = "Automatically redirect distracting apps to a productive app instead",
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.appContentShields)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.Security,
                destination = SearchDestination.Route(Screen.RedirectShield.createRoute()),
                keywords = listOf(
                    "redirect", "switch", "replace", "instead", "alternative", "swap",
                    "launch", "open", "alihkan", "ganti", "pindah"
                ),
                intents = listOf(
                    "Open a productive app instead when I tap a distracting app",
                    "Redirect me from social media to a reading or notes app",
                    "Replace bad app habits automatically when opening an app"
                ),
                concepts = setOf("block", "redirect")
            ),
            SearchableFeature(
                id = "pause_point",
                title = strings.t(F.pausePoint),
                subtitle = "Require a mindful task or mini-challenge before opening apps",
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.appContentShields)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.PauseCircle,
                destination = SearchDestination.Route(Screen.PausePoint.createRoute()),
                keywords = listOf(
                    "pause", "point", "breathe", "breathing", "math", "walk", "steps",
                    "typing", "counting", "slide", "switch", "qr", "nfc", "challenge",
                    "friction", "task", "puzzle", "wait", "nafas", "tantangan", "jeda"
                ),
                intents = listOf(
                    "Make me breathe, solve math, walk, or type before opening an app",
                    "Add friction or a mindful challenge before unlocking distracting apps",
                    "Scan a QR code or NFC tag to unlock an app"
                ),
                concepts = setOf("pause", "block")
            ),
            SearchableFeature(
                id = "bedtime",
                title = "Bedtime Mode",
                subtitle = "Wind down at night, block late-night apps, and build a sleep streak",
                breadcrumb = "Home › Sleep",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.Bedtime,
                destination = SearchDestination.Route(Screen.Bedtime.createRoute()),
                keywords = listOf(
                    "bedtime", "sleep", "night", "wind down", "schedule", "late",
                    "insomnia", "rest", "tidur", "malam", "begadang"
                ),
                intents = listOf(
                    "Stop using my phone late at night so I can sleep on time",
                    "Block distracting apps automatically during bedtime hours",
                    "Choose which essential apps stay allowed during sleep hours"
                ),
                concepts = setOf("sleep", "block", "calendar")
            ),
            SearchableFeature(
                id = "bedtime_only_when_charging",
                title = strings.t(B.onlyWhenCharging),
                subtitle = strings.t(B.onlyWhenChargingDesc),
                breadcrumb = "${strings.t(B.bedtimeMode)} › ${strings.t(B.sectionActivation)}",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.BatteryChargingFull,
                destination = SearchDestination.Route(Screen.Bedtime.createRoute()),
                keywords = (
                    strings.t(B.searchOnlyWhenChargingKeywords).split(',') +
                        BaseStrings.english(B.searchOnlyWhenChargingKeywords).split(',')
                    ).map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                intents = listOf(
                    strings.t(B.searchOnlyWhenChargingIntent1),
                    BaseStrings.english(B.searchOnlyWhenChargingIntent1),
                    strings.t(B.searchOnlyWhenChargingIntent2),
                    BaseStrings.english(B.searchOnlyWhenChargingIntent2)
                ).distinct(),
                concepts = setOf("sleep", "battery")
            ),
            SearchableFeature(
                id = "alarm",
                title = "Alarm & NeuroWake",
                subtitle = "Smart alarms with wake-up missions so you don't oversleep",
                breadcrumb = "Home › Wake Up",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.Alarm,
                destination = SearchDestination.Route(Screen.Alarm.createRoute()),
                keywords = listOf(
                    "alarm", "wake", "neurowake", "morning", "snooze", "math", "shake",
                    "qr", "barcode", "nfc", "ringtone", "sound", "bangun", "pagi"
                ),
                intents = listOf(
                    "Set a morning alarm with math, shake, QR, or wake-up missions",
                    "Stop oversleeping or snoozing my morning alarm",
                    "Verify I am fully awake using NeuroWake checks"
                ),
                concepts = setOf("wake", "pause")
            ),
            SearchableFeature(
                id = "pomodoro",
                title = strings.t(F.pomodoro),
                subtitle = strings.t(F.pomodoroDesc),
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.focusBreaks)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.Timer,
                destination = SearchDestination.Route(Screen.Pomodoro.createRoute()),
                keywords = listOf(
                    "pomodoro", "timer", "focus", "study", "work", "session", "break",
                    "deep work", "strict", "relaxed", "count up", "stopwatch", "open ended",
                    "infinite", "belajar", "kerja", "fokus", "hitung maju"
                ),
                intents = listOf(
                    "Run a timed study or deep work session with scheduled breaks",
                    "Use an open-ended count up focus stopwatch without fixed sessions",
                    "Block distracting apps while a focus timer is running",
                    "Track Pomodoro streaks and focus sessions"
                ),
                concepts = setOf("pomodoro", "block", "gamification")
            ),
            SearchableFeature(
                id = "eye_care",
                title = strings.t(F.eyeCare),
                subtitle = "Periodic 20-20-20 reminders to rest your eyes during long screen use",
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.focusBreaks)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.RemoveRedEye,
                destination = SearchDestination.Route(Screen.EyeCare.createRoute()),
                keywords = listOf(
                    "eye", "eyes", "care", "20-20-20", "vision", "strain", "blink",
                    "rest", "break", "mata", "lelah", "istirahat"
                ),
                intents = listOf(
                    "Remind me to rest my eyes every 20 minutes to reduce eye strain",
                    "Follow the 20-20-20 eye care rule while using my phone"
                ),
                concepts = setOf("eyes", "break_time", "notification")
            ),
            SearchableFeature(
                id = "grace_period",
                title = strings.t(F.gracePeriod),
                subtitle = strings.t(F.gracePeriodDesc),
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.focusBreaks)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.FreeBreakfast,
                destination = SearchDestination.Route(Screen.GracePeriod.createRoute()),
                keywords = listOf(
                    "grace", "period", "break", "free", "allowance", "window",
                    "relax", "unblock", "kelonggaran", "istirahat"
                ),
                intents = listOf(
                    "Allow a scheduled free break window where shields temporarily pause",
                    "Give myself guilt-free break times during the day"
                ),
                concepts = setOf("break_time", "calendar")
            ),
            SearchableFeature(
                id = "lockdown",
                title = strings.t(F.lockdown),
                subtitle = strings.t(F.lockdownDesc),
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.strictnessAntiBypass)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.Lock,
                destination = SearchDestination.Route(Screen.Lockdown.createRoute()),
                keywords = listOf(
                    "lockdown", "strict", "lock", "freeze", "no edit", "hard",
                    "cheat", "hours", "ketat", "kunci", "paksa"
                ),
                intents = listOf(
                    "Prevent myself from editing shields or turning off rules during set hours",
                    "Lock down Zenith settings so I cannot bypass restrictions"
                ),
                concepts = setOf("lockdown", "block", "uninstall")
            ),
            SearchableFeature(
                id = "tamper_protection",
                title = strings.t(F.tamperProtection),
                subtitle = "Anti-uninstall protection with Device Admin and PIN lock",
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.strictnessAntiBypass)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.AdminPanelSettings,
                destination = SearchDestination.Route(Screen.TamperProtection.createRoute()),
                keywords = listOf(
                    "tamper", "anti uninstall", "uninstall", "device admin", "pin",
                    "delete", "protect", "cheat", "hapus", "copot", "aman"
                ),
                intents = listOf(
                    "Stop me from uninstalling Zenith when I lose willpower",
                    "Require a PIN and Device Administrator before Zenith can be removed"
                ),
                concepts = setOf("uninstall", "lockdown", "block")
            ),
            SearchableFeature(
                id = "incentive_lock",
                title = strings.t(F.incentiveLock),
                subtitle = strings.t(F.incentiveLockDesc),
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.strictnessAntiBypass)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.Lock,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("protection")),
                keywords = listOf(
                    "incentive", "lock", "reward", "bonus", "goals", "earn",
                    "hadiah", "tujuan"
                ),
                intents = listOf(
                    "Unlock bonus app uses only after meeting my daily goals",
                    "Reward staying within goals with earned extra access"
                ),
                concepts = setOf("gamification", "lockdown", "block")
            ),
            SearchableFeature(
                id = "total_usage_pill",
                title = strings.t(F.totalUsagePill),
                subtitle = strings.t(F.totalUsagePillDesc),
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.liveHudOverlays)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.Public,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("notifications_overlays")),
                keywords = listOf(
                    "total", "usage", "pill", "floating", "overlay", "hud", "bubble",
                    "screen time", "always on", "mengambang"
                ),
                intents = listOf(
                    "Show a tiny floating pill displaying my total daily screen time",
                    "Keep my screen time visible on top of other apps"
                ),
                concepts = setOf("overlay", "stats")
            ),
            SearchableFeature(
                id = "session_usage_overlay",
                title = strings.t(F.sessionOverlay),
                subtitle = strings.t(F.sessionOverlayDesc),
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.liveHudOverlays)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.Timer,
                destination = SearchDestination.Route(Screen.HudAppearance.createRoute()),
                keywords = listOf(
                    "session", "overlay", "hud", "timer", "floating", "opacity", "size",
                    "counter", "sesi", "durasi"
                ),
                intents = listOf(
                    "Display a floating timer showing how long I have been in the current app",
                    "Adjust floating session HUD size and opacity"
                ),
                concepts = setOf("overlay", "stats")
            ),
            SearchableFeature(
                id = "usage_glimpse",
                title = strings.t(F.usageGlimpse),
                subtitle = strings.t(F.usageGlimpseDesc),
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.liveHudOverlays)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.Visibility,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("notifications_overlays")),
                keywords = listOf(
                    "glimpse", "popup", "unlock", "quick", "glance", "usage", "screen time"
                ),
                intents = listOf(
                    "Briefly show my daily screen time when unlocking my phone",
                    "Get a quick non-intrusive glimpse of today's usage"
                ),
                concepts = setOf("overlay", "stats")
            ),
            SearchableFeature(
                id = "show_current_event",
                title = strings.t(F.showCurrentEvent),
                subtitle = strings.t(F.showCurrentEventDesc),
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.liveHudOverlays)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.CalendarMonth,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("notifications_overlays")),
                keywords = listOf(
                    "calendar", "event", "meeting", "schedule", "current", "reminder",
                    "kalender", "acara", "jadwal"
                ),
                intents = listOf(
                    "Show my current calendar event on blocking overlays as a reminder",
                    "Remind me what meeting or task I should be doing right now"
                ),
                concepts = setOf("calendar", "overlay")
            ),
            SearchableFeature(
                id = "pause_media",
                title = strings.t(F.pauseMedia),
                subtitle = strings.t(F.pauseMediaDesc),
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.liveHudOverlays)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.MusicNote,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("notifications_overlays")),
                keywords = listOf(
                    "audio", "focus", "intercept", "music", "media", "sound", "pause",
                    "spotify", "youtube", "lagu", "musik", "suara"
                ),
                intents = listOf(
                    "Automatically pause music or video playback when an app gets blocked",
                    "Stop background audio from playing after a shield kicks in"
                ),
                concepts = setOf("audio", "block")
            ),
            SearchableFeature(
                id = "early_kick",
                title = strings.t(F.earlyKick),
                subtitle = strings.t(F.earlyKickDesc),
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.appContentShields)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.ExitToApp,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("protection")),
                keywords = listOf(
                    "early", "kick", "exit", "close", "auto quit", "leave", "keluar"
                ),
                intents = listOf(
                    "Kick me out of a limited app early before going over my limit",
                    "Exit distracting apps faster when time runs out"
                ),
                concepts = setOf("block")
            ),
            SearchableFeature(
                id = "battery_reset",
                title = strings.t(F.batteryReset),
                subtitle = strings.t(F.batteryResetDesc),
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.usageInsights)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.BatteryChargingFull,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("focus_tracking")),
                keywords = listOf(
                    "battery", "charge", "charging", "reset", "stats", "baterai", "cas"
                ),
                intents = listOf(
                    "Track screen time since my phone was last charged",
                    "Reset usage stats automatically after charging"
                ),
                concepts = setOf("battery", "stats")
            ),
            SearchableFeature(
                id = "website_blocking",
                title = strings.t(F.blockAdultWebsites),
                subtitle = strings.t(F.blockAdultWebsitesDesc),
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.websiteBlocking)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.Security,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("protection")),
                keywords = listOf(
                    "website", "adult", "nsfw", "porn", "blocker", "browser", "chrome",
                    "site", "domain", "filter", "situs", "dewasa", "blokir"
                ),
                intents = listOf(
                    "Block adult and NSFW websites in my mobile browser",
                    "Filter inappropriate websites automatically"
                ),
                concepts = setOf("website", "block")
            ),
            SearchableFeature(
                id = "website_keywords",
                title = strings.t(F.blockedKeywords),
                subtitle = "Block websites and searches containing specific custom words",
                breadcrumb = "${strings.t(H.protection)} › ${strings.t(F.websiteBlocking)}",
                section = SearchSection.PROTECTION,
                icon = ZenithIcons.Description,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("protection")),
                keywords = listOf(
                    "keyword", "keywords", "word", "words", "filter", "website", "url",
                    "browser", "block", "kata", "situs"
                ),
                intents = listOf(
                    "Block websites or URLs containing specific words I choose",
                    "Add custom blocked keywords for browser filtering"
                ),
                concepts = setOf("website", "block")
            ),
            SearchableFeature(
                id = "website_tracking",
                title = strings.t(F.autoTrackWebsites),
                subtitle = strings.t(F.autoTrackWebsitesDesc),
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.usageInsights)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.Language,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("focus_tracking")),
                keywords = listOf(
                    "website", "track", "tracking", "browser", "domains", "history", "situs"
                ),
                intents = listOf(
                    "Automatically track how much time I spend on websites in browsers",
                    "Monitor website screen time alongside app usage"
                ),
                concepts = setOf("website", "stats")
            ),
            SearchableFeature(
                id = "notification_status_recaps",
                title = strings.t(F.notificationsRecaps),
                subtitle = "Foreground status bar mode, daily focus recap, weekly insights, milestones, and monthly recap",
                breadcrumb = "${strings.t(H.notificationsOverlays)} › ${strings.t(F.notificationsRecaps)}",
                section = SearchSection.NOTIFICATIONS_OVERLAYS,
                icon = ZenithIcons.Notifications,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("notifications_overlays")),
                keywords = listOf(
                    "notification", "foreground", "daily recap", "weekly insight",
                    "trend", "milestone", "monthly recap", "status", "notifikasi", "laporan"
                ),
                intents = listOf(
                    "Customize the persistent notification showing daily usage or active focus",
                    "Turn on or off daily recap, weekly insight, and milestone notifications"
                ),
                concepts = setOf("notification", "stats")
            ),
            SearchableFeature(
                id = "app_categories",
                title = strings.t(F.appCategories),
                subtitle = "Group apps into custom categories like Social, Games, or Productivity",
                breadcrumb = "${strings.t(H.focusTracking)} › ${strings.t(F.usageInsights)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.Label,
                destination = SearchDestination.Route(Screen.AppCategories.createRoute()),
                keywords = listOf(
                    "categories", "category", "group", "tag", "label", "social",
                    "games", "organize", "kategori", "kelompok"
                ),
                intents = listOf(
                    "Organize apps into categories to see usage by type",
                    "Create custom app categories or reassign which category an app belongs to"
                ),
                concepts = setOf("category", "stats")
            ),

            // ========================
            // GENERAL SETTINGS
            // ========================
            SearchableFeature(
                id = "permissions",
                title = strings.t(G.permissions),
                subtitle = strings.t(G.permissionsSummary),
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Security,
                destination = SearchDestination.Permissions,
                keywords = listOf(
                    "permission", "permissions", "usage access", "overlay", "accessibility",
                    "dnd", "notification", "grant", "fix", "not working", "izin", "akses"
                ),
                intents = listOf(
                    "Grant or fix missing Android permissions so blocking and tracking work",
                    "Check usage access, overlay, DND, and accessibility permissions"
                ),
                concepts = setOf("permission")
            ),
            SearchableFeature(
                id = "guided_path",
                title = "Guided Path",
                subtitle = "Interactive step-by-step guide to explore Zenith's features",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Explore,
                destination = SearchDestination.GuidedPath,
                keywords = listOf(
                    "guide", "guided", "path", "tutorial", "onboarding", "help",
                    "walkthrough", "learn", "panduan", "bantuan"
                ),
                intents = listOf(
                    "Learn how to use Zenith with an interactive walkthrough",
                    "Reopen the onboarding guide and feature chapters"
                ),
                concepts = setOf("help", "gamification")
            ),
            SearchableFeature(
                id = "daily_screen_time_target",
                title = strings.t(G.screenTimeTarget),
                subtitle = "Set a daily screen time goal and optionally block apps when reached",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Edit,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "target", "daily", "screen time", "limit", "goal", "hours",
                    "block on limit", "batas", "harian", "durasi"
                ),
                intents = listOf(
                    "Set how many hours per day I want to limit my total phone screen time",
                    "Automatically block apps once my daily screen time target is reached"
                ),
                concepts = setOf("stats", "block", "gamification")
            ),
            SearchableFeature(
                id = "emergency_recharge",
                title = strings.t(G.emergencyRecharge),
                subtitle = "Configure cooldown time before emergency access recharges",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Shield,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "emergency", "recharge", "cooldown", "override", "bypass",
                    "charge", "darurat"
                ),
                intents = listOf(
                    "Change how long it takes for emergency app bypass uses to recharge",
                    "Make emergency overrides harder to reuse quickly"
                ),
                concepts = setOf("break_time", "block")
            ),
            SearchableFeature(
                id = "app_opening_delay",
                title = strings.t(G.appDelay),
                subtitle = "Set how long to wait before reopening an app after closing it",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.History,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "delay", "wait", "reopen", "cooldown", "seconds", "opening",
                    "tunggu", "jeda"
                ),
                intents = listOf(
                    "Make me wait a few seconds before reopening a blocked or delayed app",
                    "Change the app opening delay duration"
                ),
                concepts = setOf("pause", "break_time")
            ),
            SearchableFeature(
                id = "day_start_time",
                title = strings.t(G.dayStart),
                subtitle = "Choose what hour your daily screen time and streaks reset",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Schedule,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "day", "start", "reset", "midnight", "night owl", "time", "hour",
                    "hari", "mulai", "tengah malam"
                ),
                intents = listOf(
                    "Change when my day resets from midnight to another hour like 4 AM",
                    "Adjust daily reset time for night owls"
                ),
                concepts = setOf("sleep", "stats", "calendar")
            ),
            SearchableFeature(
                id = "blocking_mode",
                title = strings.t(G.blockingMode),
                subtitle = "Switch between Whitelist mode and Blacklist mode for app restrictions",
                breadcrumb = "Settings › ${strings.t(G.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.SwapVert,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "blocking mode", "whitelist", "blacklist", "bypass", "blocked apps",
                    "allowlist", "exempt", "skip", "daftar putih", "daftar hitam"
                ),
                intents = listOf(
                    "Choose whether to block only picked apps or allow specific apps to bypass rules",
                    "Manage whitelisted apps that skip schedules, shields, and goals"
                ),
                concepts = setOf("whitelist", "block")
            ),

            // ========================
            // APPEARANCE & LAYOUT
            // ========================
            SearchableFeature(
                id = "recap_duration_format",
                title = strings.t(F.recapDurationDaysHours),
                subtitle = strings.t(F.recapDurationDaysHoursDesc),
                breadcrumb = "Settings › ${strings.t(H.focusTracking)} › ${strings.t(F.usageInsights)}",
                section = SearchSection.FOCUS_TRACKING,
                icon = ZenithIcons.Schedule,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("focus_tracking")),
                keywords = listOf(
                    "duration", "days", "hours", "format", "recap", "profile", "long", "hari", "jam"
                ),
                intents = listOf(
                    "Show long durations over 24 hours as days and hours",
                    "Change how recap and profile durations are formatted"
                ),
                concepts = setOf("theme")
            ),
            SearchableFeature(
                id = "theme_colors",
                title = "Theme & Colors",
                subtitle = "Light/Dark mode, Dynamic Material You colors, and Elevated Surfaces",
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.themeTypography)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Palette,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = listOf(
                    "theme", "dark", "light", "system", "dynamic", "material you",
                    "expressive", "elevated", "surface", "color", "colour", "wallpaper",
                    "tema", "gelap", "terang", "warna"
                ),
                intents = listOf(
                    "Switch between Dark Mode, Light Mode, or follow system theme",
                    "Enable Material You dynamic wallpaper colors or elevated surface contrast"
                ),
                concepts = setOf("theme")
            ),
            SearchableFeature(
                id = "font_style",
                title = "Font Style & GS Flex Designer",
                subtitle = "Choose System, Google Sans Flex, or Nunito and tune variable font axes",
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.themeTypography)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.FontDownload,
                destination = SearchDestination.Route(Screen.GSFlexCustomizer.createRoute()),
                keywords = listOf(
                    "font", "gs flex", "google sans", "nunito", "typography", "text",
                    "weight", "width", "roundness", "huruf", "tulisan"
                ),
                intents = listOf(
                    "Change the app font style or customize Google Sans Flex weight and shape",
                    "Customize typography and variable font settings"
                ),
                concepts = setOf("font", "theme")
            ),
            SearchableFeature(
                id = "liquid_glass",
                title = strings.t(A.liquidGlass),
                subtitle = strings.t(A.liquidGlassDesc),
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.visualEffects)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.WaterDrop,
                destination = SearchDestination.Route(Screen.LiquidGlassCustomizer.createRoute()),
                keywords = listOf(
                    "liquid", "glass", "blur", "refraction", "translucent", "frosted",
                    "backdrop", "prism", "rainbow", "kaca", "transparan", "floating", "bar"
                ),
                intents = listOf(
                    "Enable refractive translucent Liquid Glass effect on the navigation bar",
                    "Customize glass frost, lens bend, color pop, and rainbow edge"
                ),
                concepts = setOf("theme", "navigation")
            ),
            SearchableFeature(
                id = "home_ambient_glow",
                title = strings.t(A.heroGlow),
                subtitle = "Toggle Home ambient glow, adjust base glow scale, and control idle glow motion",
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.visualEffects)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Radar,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = listOf(
                    "glow", "ambient", "hero", "home", "gradient", "balls", "background",
                    "scale", "size", "motion", "efek"
                ),
                intents = listOf(
                    "Toggle the ambient category-colored glow behind the home summary card",
                    "Adjust Home ambient glow scale or idle floating motion"
                ),
                concepts = setOf("theme")
            ),
            SearchableFeature(
                id = "floating_tab_bar",
                title = strings.t(A.floatingTabBar),
                subtitle = strings.t(A.floatingTabBarDesc),
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.interfaceMotion)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Flaky,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = listOf(
                    "floating", "tab", "bar", "nav", "navbar", "bottom", "pill",
                    "navigation", "layout", "navigasi", "melayang"
                ),
                intents = listOf(
                    "Switch between the floating pill navigation bar and classic bottom bar",
                    "Change the bottom navigation bar style"
                ),
                concepts = setOf("navigation", "theme")
            ),
            SearchableFeature(
                id = "home_focus_style",
                title = strings.t(A.homeFocusStyle),
                subtitle = strings.t(A.homeFocusStyleDesc),
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.interfaceMotion)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Category,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = (
                    strings.t(A.searchHomeFocusStyleKeywords).split(',') +
                        BaseStrings.english(A.searchHomeFocusStyleKeywords).split(',')
                    ).map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                intents = listOf(
                    strings.t(A.searchHomeFocusStyleIntent1),
                    BaseStrings.english(A.searchHomeFocusStyleIntent1),
                    strings.t(A.searchHomeFocusStyleIntent2),
                    BaseStrings.english(A.searchHomeFocusStyleIntent2)
                ).distinct(),
                concepts = setOf("theme", "home", "focus", "shield")
            ),
            SearchableFeature(
                id = "header_info_button",
                title = strings.t(A.headerInfoButton),
                subtitle = strings.t(A.headerInfoButtonDesc),
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.interfaceMotion)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Info,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = listOf(
                    "info", "header", "button", "help", "top bar", "bantuan"
                ),
                intents = listOf(
                    "Hide or show the info icon button in the top bar"
                ),
                concepts = setOf("help", "theme")
            ),
            SearchableFeature(
                id = "transitions_animations",
                title = strings.t(A.motionTransitions),
                subtitle = "Toggle Reduce Motion and adjust Material 3 Expressive animation speed",
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.interfaceMotion)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Animation,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Appearance")),
                keywords = listOf(
                    "animation", "animations", "transition", "transitions", "shared",
                    "reduce", "motion", "speed", "duration", "scale", "smooth",
                    "animasi", "kecepatan", "kurangi animasi"
                ),
                intents = listOf(
                    "Turn on Reduce Motion to simplify transitions and pause decorative motion",
                    "Speed up or slow down screen animations and transitions"
                ),
                concepts = setOf("navigation", "theme")
            ),
            SearchableFeature(
                id = "overlay_appearance",
                title = strings.t(A.overlayAppearance),
                subtitle = strings.t(A.overlayAppearanceDesc),
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.interfaceMotion)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Style,
                destination = SearchDestination.Route(Screen.OverlayAppearance.createRoute()),
                keywords = listOf(
                    "overlay", "appearance", "palette", "opacity", "transparent",
                    "fullscreen", "hue", "color", "blocking screen", "tampilan", "transparan"
                ),
                intents = listOf(
                    "Customize how blocking overlays look, their color hue, opacity, or full screen",
                    "Make the shield blocking screen full screen or change its color palette"
                ),
                concepts = setOf("overlay", "theme")
            ),
            SearchableFeature(
                id = "language_settings",
                title = strings.t(A.languageCard),
                subtitle = "Change app language or contribute community translations",
                breadcrumb = "Settings › ${strings.t(H.appearance)} › ${strings.t(A.languageCard)}",
                section = SearchSection.APPEARANCE,
                icon = ZenithIcons.Translate,
                destination = SearchDestination.Route(Screen.LanguageSettings.createRoute()),
                keywords = listOf(
                    "language", "translate", "translations", "locale", "english",
                    "indonesian", "russian", "bahasa", "terjemahan"
                ),
                intents = listOf(
                    "Change Zenith's display language or edit translations",
                    "Switch the app language to Indonesian, Russian, or English"
                ),
                concepts = setOf("language")
            ),

            // ========================
            // PRIVACY & DATA
            // ========================
            SearchableFeature(
                id = "private_hidden_apps",
                title = strings.t(G.privateHiddenApps),
                subtitle = "Hide sensitive apps from stats or exclude apps from tracking",
                breadcrumb = "Settings › ${strings.t(H.privacy)}",
                section = SearchSection.PRIVACY,
                icon = ZenithIcons.Security,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Privacy")),
                keywords = listOf(
                    "private", "hidden", "hide", "exclude", "exclusion", "secret",
                    "incognito", "untrack", "sembunyi", "privasi", "rahasia"
                ),
                intents = listOf(
                    "Hide specific apps from appearing in my screen time stats and history",
                    "Stop Zenith from tracking certain private apps"
                ),
                concepts = setOf("privacy", "stats")
            ),
            SearchableFeature(
                id = "recorded_websites",
                title = strings.t(P.recordedWebsites),
                subtitle = strings.t(P.recordedWebsitesDesc),
                breadcrumb = "Settings › ${strings.t(H.privacy)}",
                section = SearchSection.PRIVACY,
                icon = ZenithIcons.Language,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Privacy")),
                keywords = listOf(
                    "recorded", "websites", "domains", "delete", "clear", "history",
                    "browser", "privacy", "situs", "hapus"
                ),
                intents = listOf(
                    "View or delete website domains that Zenith has recorded",
                    "Clear tracked browser domain history"
                ),
                concepts = setOf("privacy", "website")
            ),
            SearchableFeature(
                id = "limited_accessibility",
                title = strings.t(P.limitedAccessibility),
                subtitle = strings.t(P.limitedAccessibilityDesc),
                breadcrumb = "Settings › ${strings.t(H.privacy)}",
                section = SearchSection.PRIVACY,
                icon = ZenithIcons.AccessibilityNew,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Privacy")),
                keywords = listOf(
                    "accessibility", "limited", "privacy", "screen", "read", "minimal"
                ),
                intents = listOf(
                    "Reduce how much screen content the accessibility service inspects",
                    "Enable privacy-focused limited accessibility mode"
                ),
                concepts = setOf("privacy", "permission")
            ),
            SearchableFeature(
                id = "notification_privacy",
                title = strings.t(P.notificationInterception),
                subtitle = "Control notification interception, excluded apps, and storing notification text",
                breadcrumb = "Settings › ${strings.t(H.privacy)}",
                section = SearchSection.PRIVACY,
                icon = ZenithIcons.NotificationsOff,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Privacy")),
                keywords = listOf(
                    "notification", "interception", "privacy", "exclude", "content",
                    "banking", "otp", "sensitive", "notifikasi", "privasi"
                ),
                intents = listOf(
                    "Exclude banking or chat apps from notification interception",
                    "Stop storing intercepted notification message contents for privacy"
                ),
                concepts = setOf("privacy", "notification")
            ),

            // ========================
            // PERFORMANCE
            // ========================
            SearchableFeature(
                id = "performance_profile",
                title = strings.t(H.performance),
                subtitle = "Tune responsiveness vs battery saver profiles and monitoring delays",
                breadcrumb = "Settings › ${strings.t(H.performance)}",
                section = SearchSection.PERFORMANCE,
                icon = ZenithIcons.Speed,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Performance")),
                keywords = listOf(
                    "performance", "battery", "saver", "responsive", "balanced",
                    "polling", "delay", "lag", "drain", "power", "baterai", "hemat", "performa"
                ),
                intents = listOf(
                    "Reduce Zenith battery drain or make blocking respond faster",
                    "Switch between Max Responsiveness, Balanced, and Battery Saver profiles"
                ),
                concepts = setOf("battery")
            ),
            SearchableFeature(
                id = "disable_tracking_unused_hours",
                title = "Disable Tracking at Unused Hours",
                subtitle = "Pause background tracking during hours when you don't use your phone",
                breadcrumb = "Settings › ${strings.t(H.performance)}",
                section = SearchSection.PERFORMANCE,
                icon = ZenithIcons.Nightlight,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Performance")),
                keywords = listOf(
                    "unused", "hours", "battery", "sleep", "tracking", "pause", "night",
                    "baterai", "hemat", "malam"
                ),
                intents = listOf(
                    "Save battery overnight by disabling tracking during unused hours",
                    "Pause usage monitoring while I am asleep"
                ),
                concepts = setOf("battery", "sleep")
            ),

            // ========================
            // DATA MANAGEMENT
            // ========================
            SearchableFeature(
                id = "backup_restore",
                title = "Backup & Restore",
                subtitle = "Auto backup to a folder, export a manual backup, or restore your database",
                breadcrumb = "Settings › ${strings.t(H.data)}",
                section = SearchSection.DATA,
                icon = ZenithIcons.Backup,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Data Management")),
                keywords = listOf(
                    "backup", "restore", "auto backup", "export", "import", "save",
                    "transfer", "new phone", "database", "cadangan", "pulihkan"
                ),
                intents = listOf(
                    "Save a backup of my usage history and settings or move to a new phone",
                    "Restore Zenith data from a previous backup file",
                    "Schedule automatic local backups to a folder"
                ),
                concepts = setOf("backup")
            ),
            SearchableFeature(
                id = "sync_on_entry",
                title = "Sync on Entry",
                subtitle = "Refresh usage stats every time you open the Usage Stats screen",
                breadcrumb = "Settings › ${strings.t(H.data)}",
                section = SearchSection.DATA,
                icon = ZenithIcons.Sync,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("Data Management")),
                keywords = listOf(
                    "sync", "refresh", "inaccurate", "wrong", "stats", "usage", "data",
                    "sinkronisasi", "perbarui"
                ),
                intents = listOf(
                    "Fix inconsistent or outdated screen time numbers when opening stats",
                    "Automatically refresh usage statistics every time I view them"
                ),
                concepts = setOf("backup", "stats")
            ),

            // ========================
            // SCREENS & INSIGHTS
            // ========================
            SearchableFeature(
                id = "focus_hub",
                title = "Shields, Goals & Schedules",
                subtitle = "Create app or website Shields, daily Goals, and recurring Schedules",
                breadcrumb = "Focus Tab",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.Shield,
                destination = SearchDestination.Tab(Screen.Focus.route),
                keywords = listOf(
                    "focus", "shield", "shields", "goal", "goals", "schedule", "schedules",
                    "block app", "block website", "limit app", "blokir", "jadwal", "fokus"
                ),
                intents = listOf(
                    "Block a specific app or website with a Shield",
                    "Set a daily usage time limit Goal on an app",
                    "Create a recurring blocking Schedule for work or study hours"
                ),
                concepts = setOf("block", "calendar", "gamification", "website")
            ),
            SearchableFeature(
                id = "usage_stats",
                title = "Usage Stats",
                subtitle = "Detailed hourly, daily, and category breakdown of app & website usage",
                breadcrumb = "Home › Usage Stats",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.BarChart,
                destination = SearchDestination.Route(Screen.UsageStats.createRoute()),
                keywords = listOf(
                    "usage", "stats", "screen time", "history", "hourly", "chart",
                    "graph", "breakdown", "most used", "statistik", "riwayat", "grafik"
                ),
                intents = listOf(
                    "See which apps I spend the most time on today and this week",
                    "Inspect hourly screen time charts and detailed usage history"
                ),
                concepts = setOf("stats")
            ),
            SearchableFeature(
                id = "profile",
                title = "Profile & Customization",
                subtitle = "Edit your name, bio, avatar, banner, borders, and profile shapes",
                breadcrumb = "Profile",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.Person,
                destination = SearchDestination.Route(Screen.Profile.createRoute()),
                keywords = listOf(
                    "profile", "avatar", "photo", "name", "bio", "banner", "border",
                    "shape", "title", "profil", "foto", "nama"
                ),
                intents = listOf(
                    "Change my profile name, avatar picture, banner, or avatar border",
                    "View my overall Zenith progress and stats card"
                ),
                concepts = setOf("gamification", "theme")
            ),
            SearchableFeature(
                id = "recap",
                title = "Monthly Recap",
                subtitle = "Interactive story summary of your screen time, streaks, and persona",
                breadcrumb = "Profile › Recap",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.AutoAwesome,
                destination = SearchDestination.Route(Screen.Recap.createRoute()),
                keywords = listOf(
                    "recap", "wrapped", "monthly", "story", "summary", "persona",
                    "receipt", "rekap", "ringkasan"
                ),
                intents = listOf(
                    "View my monthly wrapped story and screen time recap",
                    "See my focus persona and top apps summary"
                ),
                concepts = setOf("stats", "gamification")
            ),
            SearchableFeature(
                id = "achievements",
                title = "Achievements",
                subtitle = "Track badges, milestones, and tier progress across Zenith",
                breadcrumb = "Profile › Achievements",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.EmojiEvents,
                destination = SearchDestination.Route(Screen.Achievements.createRoute()),
                keywords = listOf(
                    "achievements", "badges", "trophies", "milestones", "unlock",
                    "pencapaian", "lencana"
                ),
                intents = listOf(
                    "See unlocked achievements, badges, and milestone progress"
                ),
                concepts = setOf("gamification")
            ),
            SearchableFeature(
                id = "level_xp",
                title = "Level & XP",
                subtitle = "View your XP progression, level milestones, and unlocked cosmetics",
                breadcrumb = "Profile › Level",
                section = SearchSection.NAVIGATION,
                icon = ZenithIcons.Stars,
                destination = SearchDestination.Route(Screen.Level.route),
                keywords = listOf(
                    "level", "xp", "experience", "rank", "progression", "unlock", "tier"
                ),
                intents = listOf(
                    "Check my current XP level and see what cosmetics unlock next"
                ),
                concepts = setOf("gamification")
            ),
            SearchableFeature(
                id = "about_updates",
                title = strings.t(StringKey.About.title),
                subtitle = "Check for updates, read changelog, export diagnostic report, or enable Developer Mode",
                breadcrumb = "Settings › ${strings.t(StringKey.About.title)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Update,
                destination = SearchDestination.Tab(Screen.Settings.route),
                keywords = listOf(
                    "about", "version", "update", "changelog", "diagnostic", "bug report",
                    "github", "developer mode", "tentang", "versi", "pembaruan"
                ),
                intents = listOf(
                    "Check if a newer version of Zenith is available or view the changelog",
                    "Export a diagnostic zip report for bug reporting",
                    "Enable Developer Mode from app version info"
                ),
                concepts = setOf("help", "backup")
            ),

            SearchableFeature(
                id = "experimental_hub",
                title = strings.t(H.experimental),
                subtitle = strings.t(H.experimentalSummary),
                breadcrumb = "Settings › ${strings.t(H.experimental)}",
                section = SearchSection.GENERAL,
                icon = ZenithIcons.Science,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("experimental")),
                keywords = listOf(
                    "experimental", "beta", "screen time engine", "digital wellbeing",
                    "stayfree", "raw event cache", "usage engine", "eksperimental"
                ),
                intents = listOf(
                    "Try alternative screen time calculation engines like Digital Wellbeing Style or StayFree Style",
                    "Enable local raw usage event cache in Room"
                ),
                concepts = setOf("stats", "backup")
            ),

            // ========================
            // DEVELOPER TOOLS (gated)
            // ========================
            SearchableFeature(
                id = "developer_hub",
                title = strings.t(H.developer),
                subtitle = strings.t(H.developerSummary),
                breadcrumb = "Settings › ${strings.t(H.developer)}",
                section = SearchSection.DEVELOPER,
                icon = ZenithIcons.Build,
                destination = SearchDestination.Route(Screen.SettingsCategory.createRoute("developer")),
                keywords = listOf("developer", "debug", "logs", "testing", "test", "overrides"),
                intents = listOf("Open developer testing tools, log viewers, and overrides"),
                concepts = setOf("help"),
                requiresDeveloperMode = true
            ),
            SearchableFeature(
                id = "database_debug",
                title = "Database Records",
                subtitle = "Inspect and edit raw local Room database entries",
                breadcrumb = "Developer › Database",
                section = SearchSection.DEVELOPER,
                icon = ZenithIcons.Storage,
                destination = SearchDestination.Route(Screen.DatabaseDebug.route),
                keywords = listOf("database", "db", "sql", "room", "records", "debug"),
                intents = listOf("Inspect raw local database records"),
                concepts = setOf("backup", "help"),
                requiresDeveloperMode = true
            ),
            SearchableFeature(
                id = "data_repairment",
                title = "Data Repairment",
                subtitle = "Diagnose and repair inconsistent usage records",
                breadcrumb = "Developer › Repair",
                section = SearchSection.DEVELOPER,
                icon = ZenithIcons.Healing,
                destination = SearchDestination.Route(Screen.DataRepairment.route),
                keywords = listOf("repair", "repairment", "fix", "corrupt", "data", "debug"),
                intents = listOf("Repair broken or inconsistent usage database entries"),
                concepts = setOf("backup", "stats", "help"),
                requiresDeveloperMode = true
            ),
            SearchableFeature(
                id = "screen_time_debug",
                title = "Usage Diagnostics",
                subtitle = "Compare Android UsageStats events and Zenith screen time calculations",
                breadcrumb = "Developer › Diagnostics",
                section = SearchSection.DEVELOPER,
                icon = ZenithIcons.Troubleshoot,
                destination = SearchDestination.Route(Screen.ScreenTimeDebug.route),
                keywords = listOf("diagnostics", "screen time", "usage", "debug", "events"),
                intents = listOf("Debug why screen time numbers differ from Android Digital Wellbeing"),
                concepts = setOf("stats", "help"),
                requiresDeveloperMode = true
            )
        )

        return if (includeDeveloper) items else items.filterNot { it.requiresDeveloperMode }
    }
}
