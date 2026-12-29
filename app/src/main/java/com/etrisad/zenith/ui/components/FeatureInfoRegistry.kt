package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route?.startsWith("usage_stats") == true -> usageStats
        route?.startsWith("bedtime") == true -> bedtime
        route?.startsWith("alarm") == true -> alarm
        route?.startsWith("grace_period") == true -> gracePeriod
        route?.startsWith("eye_care") == true -> eyeCare
        route?.startsWith("reels_shield") == true -> reelsShield
        route?.startsWith("redirect_shield") == true -> redirectShield
        route?.startsWith("app_categories") == true -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route?.startsWith("lockdown") == true -> lockdown
        route?.startsWith("tamper_protection") == true -> tamperProtection
        route?.startsWith("pomodoro") == true -> pomodoro
        route?.startsWith("pause_point?") == true || route == "pause_point" -> pausePoint
        route?.startsWith("profile") == true -> profile
        route?.startsWith("achievements") == true -> achievements
        route == Screen.Level.route -> level
        route?.startsWith("recap") == true -> recap
        route?.startsWith("pause_point_type") == true -> pausePointType
        route?.startsWith("overlay_appearance") == true -> overlayAppearance
        route?.startsWith("liquid_glass_customizer") == true -> liquidGlassCustomizer
        route?.startsWith("hud_appearance") == true -> hudAppearance
        route?.startsWith("gs_flex_customizer") == true -> gsFlexCustomizer
        route == Screen.DatabaseDebug.route -> databaseDebug
        route == Screen.DataRepairment.route -> dataRepairment
        route == Screen.SystemUsageDebug.route -> systemUsageDebug
        route == Screen.ScreenTimeDebug.route -> screenTimeDebug
        route == Screen.FontTest.route -> fontTest
        route?.startsWith("language_settings") == true -> languageSettings
        route?.startsWith("translation_languages") == true -> translationLanguages
        route?.startsWith("translation_strings") == true -> translationStrings
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features", "protection" -> protectionCategory
            "focus_tracking" -> focusTrackingCategory
            "notifications_overlays" -> notificationsOverlaysCategory
            "appearance" -> appearanceCategory
            "performance" -> performanceCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            "developer" -> developerCategory
            else -> null
        }
        else -> null
    }

    private val home = FeatureInfo(
        title = "Home",
        summary = "Your daily dashboard for screen time, streaks, and quick access to everything Zenith offers.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's screen time against your daily target with a live progress bar and current streak.",
                "Compares today with yesterday and highlights your weekly trend.",
                "Surfaces your active Goals and Shields so you always know what is protecting your attention."
            ),
            FeatureInfoSections.whatYoullSee(
                "Animated usage dashboard with a wavy progress bar, streak flame badge, and Yesterday/Trend cards.",
                "Usage history calendar (tap a bar to inspect a specific day) and an expandable Top Used Apps list.",
                "Quick Actions row (Bedtime, Alarm, Stats, Pomodoro) and Apps/Websites tabs with active Goals & Shields."
            ),
            FeatureInfoSections.tips(
                "Tap the dashboard to change your daily target, presets like 2h/4h/6h are available.",
                "Pull down anywhere to refresh your stats.",
                "New installs need about 3 days of data before history and trends become reliable."
            )
        )
    )

    private val focus = FeatureInfo(
        title = "Focus",
        summary = "The central hub for building distraction controls: app & website Shields, usage Goals, and blocking Schedules.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shields block or gate chosen apps and websites whenever you try to open them.",
                "Goals let apps run freely but reward staying under a usage limit with streaks and incentives.",
                "Schedules activate shields automatically at set days and times."
            ),
            FeatureInfoSections.whatYoullSee(
                "Apps/Websites tabs listing Active Goals, Active Shields, and Schedules with sortable headers.",
                "An expanding + button to add a Shield, Goal, or Schedule.",
                "A red banner when editing is restricted by Lockdown hours."
            ),
            FeatureInfoSections.tips(
                "Long-press any item to enter multi-selection mode, then long-press again to toggle more items.",
                "Deleting requires completing the 3-lever confirmation puzzle on purpose, friction helps you reconsider.",
                "Website shielding needs the Accessibility Service enabled."
            )
        )
    )

    private val settings = FeatureInfo(
        title = "Settings",
        summary = "Global preferences and the entry point to every category of Zenith's configuration.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Controls global behavior: screen-time target, emergency recharge, delay-app duration, day start time, and permissions.",
                "Routes into categorized settings: Features, Appearance, Performance, Data Management, and Developer.",
                "Handles app updates and changelog access."
            ),
            FeatureInfoSections.whatYoullSee(
                "A featured carousel surfacing updates and shortcuts.",
                "General settings blocks plus one card per category.",
                "An About section with developer-mode toggle and update options."
            ),
            FeatureInfoSections.tips(
                "Updates are checked automatically on open if enabled; otherwise use the manual check button.",
                "Bypass Restrictions and Private & Hidden Apps are managed via sheets inside General Settings.",
                "Enable developer mode in About to unlock extra categories and tools."
            )
        )
    )

    private val redirectShield = FeatureInfo(
        title = "Redirect Shield",
        summary = "Bounce you back to the home screen when a shielded app is opened while a trigger app is active.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Opening any shielded app while a trigger app is in the foreground sends you straight back home.",
                "Whitelisted apps stay exempt, so they can still open shielded apps without being redirected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A master toggle, an accessibility warning when the service is off, and three dedicated app lists.",
                "Shielded Apps, Whitelisted Apps, and Trigger Apps each open a full-screen multi-app selector with search, select all, and per-app checkboxes."
            ),
            FeatureInfoSections.tips(
                "Pick a few trigger apps you actually work inside, and the shield arms every time you open one.",
                "Whitelist the launcher or a trusted app if you still need to reach a shielded app on purpose.",
                "Zenith's accessibility service must stay enabled for app switches to be detected."
            )
        )
    )

    private val usageStats = FeatureInfo(
        title = "Usage Stats",
        summary = "Deep-dive analytics of your screen time by day, hour, app, website, and focus category, plus personal insights.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Breaks usage down into Shield / Goal / Other categories and shows where your hours actually go.",
                "Detects patterns like peak hours, efficiency score, sessions, and a time profile (e.g. Night Owl)."
            ),
            FeatureInfoSections.whatYoullSee(
                "A donut chart per category, hourly bar chart (bedtime hours tinted), and weekly trend calendar.",
                "Per-hour drill-down lists ('Apps used at HH:00') with Usage/Recent sorting.",
                "Highlight and About You sections with heatmap, snapshot stamps, and weekly stats."
            ),
            FeatureInfoSections.tips(
                "Tap a donut segment to highlight that category across the charts.",
                "Tap any hour bar to expand its app breakdown; tap the Time Profile card to jump to your peak hour.",
                "Pull down to refresh, with Smart Repair enabled it also recalculates inconsistent records."
            )
        )
    )

    private val bedtime = FeatureInfo(
        title = "Bedtime",
        summary = "A nightly mode that keeps you off distracting apps during sleep hours, gamified with streaks.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Blocks non-allowed apps during your bedtime window and counts a streak for every night you respect it.",
                "Optional companions: wind-down notification before bed, Do Not Disturb, and pre-bed restrictions."
            ),
            FeatureInfoSections.whatYoullSee(
                "A large breathing countdown ring showing when bedtime ends or starts, plus weekday picker.",
                "Current/best streak cards, a Bedtime Activity hourly chart, and History/Efficiency cards.",
                "Settings cards for allowed apps, wind-down notification, DND, and restrictions."
            ),
            FeatureInfoSections.tips(
                "Turning bedtime OFF mid-window intentionally requires the hardest confirmation (10 levers in 10 seconds).",
                "Add trusted apps (e.g. music, phone) to Allowed Apps so they skip the bedtime block, their Shields and Goals still apply.",
                "Tap an activity bar to see exactly which apps were used at that hour."
            )
        )
    )

    private val alarm = FeatureInfo(
        title = "Alarm",
        summary = "A full alarm clock built to get you out of bed, integrated with Zenith's anti-oversleep tooling.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Fires alarms with rich wake-up enforcement: pause-point dismiss missions, spoken phrases, gradual volume, and snooze limits.",
                "Can auto-open selected 'wake up' apps when dismissed so you start your morning routine."
            ),
            FeatureInfoSections.whatYoullSee(
                "Alarm cards grouped by day with name, oversized time, live countdown chip, and repeat/vibrate icons.",
                "A sort control (Time / Name / Closest), a + button to add alarms, and a detailed edit sheet.",
                "Today-active alarms highlight with primary-container color."
            ),
            FeatureInfoSections.tips(
                "Swipe an alarm row left/right for edit and delete actions.",
                "Long-press to enter selection mode for bulk deletion (3-lever puzzle).",
                "Changing an alarm's time or days re-enables it automatically; the master switch in the header gates all alarms."
            )
        )
    )

    private val gracePeriod = FeatureInfo(
        title = "Grace Period",
        summary = "A scheduled daily window (up to 2 hours) in which every Zenith restriction is lifted, making blocking sustainable instead of absolute.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "During the window, shields, schedules, and bedtime will not block any app.",
                "Outside the window, all protections return automatically, no manual re-enabling needed.",
                "Optional Weekly Edit Lock (off by default): when enabled, changing the window or days is limited to one change per week, and each change starts a 7-day lock on these settings only. Your app blocking is never affected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card, a pulsing countdown ring ('Grace period ends in…' / 'Starts in…'), and time pickers.",
                "A weekday selector so the window only applies on chosen days.",
                "A Weekly Edit Lock card (off by default) with a countdown note while it is active, and a confirmation dialog before each change that starts the lock."
            ),
            FeatureInfoSections.tips(
                "Plan a realistic window (max 2 hours) and repeat days, then double-check the confirmation dialog. With the edit lock enabled, even unselecting a single day counts as the weekly change.",
                "Wrap-around times are supported, so windows can span midnight.",
                "Enable Weekly Edit Lock once your window is settled to protect it from impulsive edits; turning the lock back off requires the 10-lever confirmation.",
                "Disabling the window mid-session requires the 10-lever confirmation but does not consume the weekly change; only window and days edits do.",
                "Combine with Lockdown if you want editing protected while grace period is off."
            )
        )
    )

    private val eyeCare = FeatureInfo(
        title = "Eye Care",
        summary = "Applies the 20-20-20 rule: after a stretch of screen time you get a short, unskippable rest overlay.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Tracks continuous usage and forces a brief rest break so your eyes can recover.",
                "Both the work length and rest length are tunable."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card, a Work Time slider (1–60 min), and a Rest Time slider (5–60 sec).",
                "While active, a full-screen rest overlay appears when work time expires."
            ),
            FeatureInfoSections.tips(
                "Classic guidance is ~20 minutes of work followed by ~20 seconds looking away, both sliders let you adapt it.",
                "Sliders commit on release, so drag freely until the value feels right.",
                "The break overlay is intentionally unskippable, that's the point."
            )
        )
    )

    private val reelsShield = FeatureInfo(
        title = "Reels Shield",
        summary = "One shared daily limit for short videos, optional per-app limits, and an automatic back-press when a limit is reached. Apps are categorized as fully supported, partial support, or untested based on detection accuracy.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Counts short videos watched across tracked apps, with every short-video feed sharing the same daily limit.",
                "Fully supported apps offer precise detection, whereas partial support apps may occasionally miss or over-count swipes on secondary screens like comment sections or post details.",
                "Untested apps are tracked normally, but their detection logic has not been specifically fine-tuned.",
                "Shares a single daily limit across all tracked apps while maintaining a per-app breakdown of today's videos.",
                "Allows setting individual app limits below the shared limit, enforcing whichever limit is stricter.",
                "Presses back automatically when opening or scrolling short videos once the shared limit or an app limit is reached."
            ),
            FeatureInfoSections.whatYoullSee(
                "A visual progress ring showing remaining videos, alongside stat cards for today's usage, active apps, total lifetime count, and shield status.",
                "Text inputs for setting limits, including the shared daily limit and individual app caps in a per-app usage list.",
                "A tracked-app selector and a 14-day history chart showing daily usage broken down by app."
            ),
            FeatureInfoSections.tips(
                "Zenith's accessibility service must be active, as scroll detection requires full accessibility mode.",
                "Detection algorithms only track short-video feeds, never home feeds, comments, or post descriptions.",
                "Lowering the shared limit on busy days automatically tightens per-app caps. The floating overlay displays your remaining limit and current session count."
            )
        )
    )

    private val appDetail = FeatureInfo(
        title = "App Detail",
        summary = "Everything about a single app: its usage, streak, limits, and the shield or goal attached to it.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's usage against this app's limit/goal, yesterday comparison, trend, and streak.",
                "Lets you manage the app's Shield or Goal directly, including pausing it temporarily."
            ),
            FeatureInfoSections.whatYoullSee(
                "Header with the app icon (dimmed when blocked), streak badge, and SHIELD/GOAL type chip.",
                "'Today's Usage' hero card, Yesterday/Trend stat cards, a 21-day history chart, and an hourly chart.",
                "Battery usage, Peak Usage Hour, and Pause/Delete actions when a focus is active."
            ),
            FeatureInfoSections.tips(
                "Use the pencil icon in the top bar to open this app's shield/goal settings sheet.",
                "Pausing asks for a duration via the lever sheet; deleting requires the 3-lever puzzle.",
                "Pull down to refresh the stats."
            )
        )
    )

    private val lockdown = FeatureInfo(
        title = "Lockdown",
        summary = "Schedule hours during which Focus-screen editing is completely blocked, protecting your controls from your future self.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "During lockdown hours you cannot add, edit, or delete shields, goals, or schedules.",
                "Disabling lockdown mid-session deliberately requires the hardest confirmation."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card and a large countdown ring ('Lockdown starts in…' / red 'ends in…' while active).",
                "Start/end time pickers, weekday selector, and a Disable Lockdown button."
            ),
            FeatureInfoSections.tips(
                "Set lockdown for your most impulsive hours (e.g. late night).",
                "Turning it on is easy on purpose; disabling takes 10 levers within 10 seconds, and time/days cannot be changed while active.",
                "Combine with Grace Period so breaks stay planned, not improvised."
            )
        )
    )

    private val tamperProtection = FeatureInfo(
        title = "Tamper Protection",
        summary = "Anti-uninstall: Zenith becomes a device administrator, so Android asks for an extra step before it can be uninstalled.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Registers Zenith as a device administrator so Android requires an extra deactivation step before the app can be uninstalled.",
                "Requires a user-set 4-8 digit PIN to turn protection off or change it.",
                "Optionally blocks turning protection off during Lockdown hours."
            ),
            FeatureInfoSections.whatYoullSee(
                "A status card showing whether protection is active or whether administrator rights were revoked outside the app.",
                "A device administrator activation prompt when enabling, and a PIN sheet for every sensitive change."
            ),
            FeatureInfoSections.tips(
                "Set the PIN before you need it, it is the only way to turn protection off inside Zenith.",
                "If Android no longer lists Zenith as an administrator, use Re-activate to restore protection.",
                "A factory reset or deactivating the administrator in system settings cannot be blocked; Zenith warns you if it happens."
            )
        )
    )

    private val pomodoro = FeatureInfo(
        title = "Pomodoro",
        summary = "A focus timer that breaks work into sessions separated by short breaks, with optional app lockdown and XP rewards.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Runs repeating focus/break cycles with configurable lengths, session counts, and long-break cadence.",
                "Optionally blocks distracting apps for the whole session, enforced behind a puzzle.",
                "Relaxed Mode skips Pomodoro blocking so only your regular Zenith shields apply, and pays up to 5% less XP.",
                "Completing a focus session earns XP based on its length.",
                "Daily Pomodoro streaks add bonus XP: +1% per streak day, capped at +30% on day 30."
            ),
            FeatureInfoSections.whatYoullSee(
                "A big wavy circular countdown that changes color between session, break, and paused states.",
                "A Pomodoro Streak card with your current/best streak and the XP multiplier for your next session.",
                "Configuration cards for durations, sessions, App Protection toggles, and the Allowed Apps picker.",
                "Named presets you can save, load, and delete (e.g. 'Work', 'Study')."
            ),
            FeatureInfoSections.tips(
                "Emptying the allowed-apps selection means every non-system app is blocked during sessions.",
                "Ending a session early requires the 10-lever confirmation, commit before you start.",
                "Pause keeps app blocking on but lets notifications through; break has a 30 min cooldown.",
                "Turn on Relaxed Mode when you only want the timer and XP, not an extra app lockdown.",
                "Keep your Pomodoro streak alive to grow the XP boost toward its 1.30x cap at 30 days."
            )
        )
    )

    private val pausePoint = FeatureInfo(
        title = "Pause Point",
        summary = "Requires completing a small task before a block overlay lets you through, a speed bump against mindless unblocking.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "When an interception fires, a random enabled task must be completed before continuing.",
                "You choose which task types may appear from the toggles below."
            ),
            FeatureInfoSections.whatYoullSee(
                "Task type cards with individual switches (waiting, breathing, walk, QR/NFC scan, number slide, switch, math, counting, typing, goal-app choice).",
                "For QR/NFC scan: how many codes/tags are saved and a shortcut to the QR/NFC setup screens.",
                "The header switch quickly enables/disables the whole feature."
            ),
            FeatureInfoSections.tips(
                "Enable multiple task types so the challenge stays unpredictable.",
                "If you enable QR/NFC scanning, register codes/tags first, otherwise the task cannot be satisfied.",
                "Fewer enabled types = faster unblock, more types = stronger friction."
            )
        )
    )

    private val profile = FeatureInfo(
        title = "Profile",
        summary = "Your identity, lifetime top apps, activity heatmap, streak, XP level, and achievements, all computed offline.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows your banner, photo, name, and bio (tap the edit icons to change them).",
                "Top 3 lifetime apps come from an incremental snapshot so the full history is never re-summed on every open."
            ),
            FeatureInfoSections.whatYoullSee(
                "Activity heatmap, screen time streak, and an XP level that rewards staying under shield limits and hitting goal targets.",
                "Explorer badges for trying Zenith features and tiered accumulation badges (star, moon, sun, comet, crown, diamond, trophy).",
                "A Share button that renders your profile to an image you can send anywhere."
            ),
            FeatureInfoSections.tips(
                "XP is awarded once per day: shields pay for unused headroom, goals pay for reaching or passing the target.",
                "Achievement tiers use custom roman numerals, collect higher tiers by growing streaks and saved time."
            )
        )
    )

    private val achievements = FeatureInfo(
        title = "Achievements",
        summary = "Every badge in one place: explorer badges for trying features and tiered accumulation badges with unlock history.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists all achievements grouped by Explorer and Accumulation with live progress.",
                "Tapping a badge opens its detail: tier ladder (before, current, next) and unlock dates."
            ),
            FeatureInfoSections.whatYoullSee(
                "Grouped rows with progress bars and numeric targets.",
                "Custom roman tier icons from star up to trophy."
            ),
            FeatureInfoSections.tips(
                "New unlocks also pop up as a springy banner on the Profile screen."
            )
        )
    )

    private val recap = FeatureInfo(
        title = "Recap",
        summary = "Your month in focus: personalized Zenith Focus Capsule card, tabbed summaries, and an immersive story playback.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Builds a personalized Focus Capsule card for the current month or earlier periods from recorded usage data.",
                "Unlocks once the period has at least 7 tracked days and 3 apps.",
                "Play the recap story directly from the card to experience an immersive animated wrapped presentation of your screen time, app highlights, and habits.",
                "Everything is derived on read, so data repairs, restored backups, or deleted apps are instantly reflected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A personalized Focus Capsule card with your equipped profile shape, custom banner, and period label, accompanied by tabbed summary cards (Time, Apps, Categories, Habits).",
                "An archive of earlier periods to explore past recaps and insights.",
                "Share or copy a text summary of the period from the hub, and manage monthly recap notifications in features."
            )
        )
    )

    private val level = FeatureInfo(
        title = "Level",
        summary = "Your XP level, level rewards, and daily XP history.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Tracks total XP and shows progress to the next level, each level needs more XP than the last.",
                "Level milestones unlock titles, avatar borders, profile shapes, and background shapes you can equip from the card rows.",
                "Shields earn XP for staying under the limit: less usage means more XP, and going over the limit gives 0.",
                "Goals earn XP for reaching the target, plus a bonus for going over it.",
                "Completed Pomodoro focus sessions earn XP based on focus time, Relaxed Mode pays slightly less.",
                "Finishing onboarding guide steps also grants a one-time XP bonus."
            ),
            FeatureInfoSections.whatYoullSee(
                "Titles from Initiate up to Infinite, avatar rings growing from 1 solid color to a 5-color gradient, and both profile and background shape tracks.",
                "The 5th ring of each color group is animated: Rose shines, Lagoon, Candy, Spring, and Eternity spin.",
                "Unlocked rewards turn primary-colored; locked ones stay neutral until their level is reached.",
                "Daily XP cards paged by day with date pills, saved screen time per day, the change versus the previous day, and an expandable XP Breakdown showing which shields, goals, and focus sessions earned the XP."
            ),
            FeatureInfoSections.tips(
                "Tap an unlocked reward to equip it, tap again to unequip.",
                "Swipe the Daily XP cards or tap a date pill to move between days, then expand XP Breakdown to see where that day's XP came from.",
                "Daily XP keeps the last 30 recorded days, older entries are trimmed automatically.",
                "Your equipped title also appears on the shared profile card."
            )
        )
    )

    private val pausePointType = FeatureInfo(
        title = "Pause Point Task",
        summary = "Tune exactly how each Pause Point task behaves so the difficulty matches your intent.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Sliders and switches let you set the size/duration of each task type independently.",
                "Values you choose here are what the Pause Point overlay will actually use."
            ),
            FeatureInfoSections.whatYoullSee(
                "A header card describing the task type.",
                "Per-type controls, e.g. wait duration, breathing rounds, steps, grid size, math range, counting target, or the typing-text pool.",
                "QR Scan and NFC Scan register their codes and tags right here on this screen."
            ),
            FeatureInfoSections.tips(
                "Changes save instantly and apply to the next generated pause task.",
                "If you enable QR scanning, register codes first, otherwise the task cannot be satisfied. Same for NFC tags.",
                "Choose App uses your goal apps automatically.",
                "Defaults match the original values, so untouched tasks behave exactly as before."
            )
        )
    )

    private val overlayAppearance = FeatureInfo(
        title = "Overlay Appearance",
        summary = "Customize how blocking and interception overlays look, with a live preview of the real thing.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Controls the color theme, transparency, and layout of the bottom-sheet overlays shown when something is blocked."
            ),
            FeatureInfoSections.whatYoullSee(
                "A live Preview card rendering the actual overlay for 'Example App'.",
                "Color Theme swatches (including Dynamic and Custom), an Opacity slider, and a Full-Screen toggle."
            ),
            FeatureInfoSections.tips(
                "Watch the preview while dragging the opacity slider to find a level that's visible but not blinding.",
                "Custom unlocks a hue slider for a fully personal palette.",
                "Full-screen makes the sheet fill the display, useful if small sheets tempt you to peek around them."
            )
        )
    )

    private val liquidGlassCustomizer = FeatureInfo(
        title = "Liquid Glass",
        summary = "Fine-tune the translucent backdrop glass effect across floating bars, header buttons, FABs, and pop-up banners.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Adjusts frost blur, edge lens refraction, color boost, and prism shimmer in real time."
            ),
            FeatureInfoSections.whatYoullSee(
                "A live preview stage that updates as you drag each slider, plus a Reset button when customized."
            ),
            FeatureInfoSections.tips(
                "Watch the floating pill in the preview and the top bar buttons as you adjust Glass Frost and Lens Bend.",
                "Rainbow Edge adds subtle chromatic dispersion on Android 13 and newer."
            )
        )
    )

    private val hudAppearance = FeatureInfo(
        title = "HUD Appearance",
        summary = "Customize the floating Session Usage HUD size and opacity against a live preview of your wallpaper.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lets you toggle the floating Session Usage Overlay and tune how large and opaque the HUD pill looks while an app is allowed."
            ),
            FeatureInfoSections.whatYoullSee(
                "A live wallpaper preview card with the floating circular progress HUD, plus Size and Opacity sliders and a Reset pill."
            ),
            FeatureInfoSections.tips(
                "Lower opacity slightly if you want the timer visible without distracting from reading or videos."
            )
        )
    )

    private val gsFlexCustomizer = FeatureInfo(
        title = "GS Flex Designer",
        summary = "Live-tune Zenith's variable Google Sans Flex typography, style by style.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Adjusts font axes (weight, width, etc.) per text style and previews the result instantly."
            ),
            FeatureInfoSections.whatYoullSee(
                "A preview card with wordmark, headline, and body samples.",
                "Preset chips (Zenith / Neo / Impact / Airy) and a custom switch unlocking fine-grained axis sliders."
            ),
            FeatureInfoSections.tips(
                "Start from a preset, then flip 'Use Custom Variable' to fine-tune individual axes.",
                "Use copy/save to keep configurations you like before experimenting further."
            )
        )
    )

    private val protectionCategory = FeatureInfo(
        title = "Protection",
        summary = "Configure app friction shields, anti-bypass protections, and website blocking rules.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "App & Content Shields: Mindful Gateway pauses before opening apps, Pause Point adds unlock tasks, Reels Shield caps short videos, Redirect Shield swaps distracting apps, and Early Kick warns 5 minutes before a limit.",
                "Strictness & Anti-Bypass: Lockdown freezes edits during scheduled hours, Tamper Protection guards against uninstalling, and Incentive Lock unlocks shields progressively via goals.",
                "Website Blocking: filter adult content and block custom URL keywords."
            ),
            FeatureInfoSections.whatYoullSee(
                "Three grouped sections separating daily shields, strictness commitments, and web filters."
            ),
            FeatureInfoSections.tips(
                "Incentive Lock gives bonus uses at 25% and 50% goal completion. Disabling it starts a 1-hour countdown you can still cancel.",
                "Turn on Mindful Gateway to configure shared defaults or exclude specific apps."
            )
        )
    )

    private val focusTrackingCategory = FeatureInfo(
        title = "Focus & Stats",
        summary = "Manage focus timers, scheduled breaks, eye rest reminders, and usage tracking preferences.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Focus & Breaks: run Pomodoro sessions, set daily Grace Period break windows, and enable 20-20-20 Eye Care reminders.",
                "Usage & Insights: organize App Categories, auto-track website time, track usage since last charge, and format long durations as days and hours."
            ),
            FeatureInfoSections.whatYoullSee(
                "Dedicated sub-screens for Pomodoro, Grace Period, Eye Care, and App Categories alongside tracking toggles."
            ),
            FeatureInfoSections.tips(
                "Organizing App Categories makes Home trends and ambient glow colors more accurate."
            )
        )
    )

    private val notificationsOverlaysCategory = FeatureInfo(
        title = "Alerts & HUD",
        summary = "Control floating HUD overlays, overlay media behavior, persistent status notifications, and recap alerts.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Live HUD & Overlays: toggle Session Usage Overlay (with a live HUD Appearance customizer), Usage Glimpse, Total Usage Pill, current calendar event, and Pause Media on overlay.",
                "Notifications & Recaps: choose persistent status notification mode and toggle Daily Focus Recap, Weekly Insight, Trend Milestones, and Monthly Recap alerts."
            ),
            FeatureInfoSections.whatYoullSee(
                "Two sections separating on-screen overlays from notification alerts."
            ),
            FeatureInfoSections.tips(
                "Enable Session Usage Overlay to unlock Customize HUD with a live wallpaper preview."
            )
        )
    )

    private val appearanceCategory = FeatureInfo(
        title = "Appearance",
        summary = "Personalize Zenith's theme, typography, visual effects, interface, motion, and language.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Theme & Typography: pick light or dark theme, Dynamic Color on Android 12+, Elevated Surfaces, and app fonts including GS Flex Designer.",
                "Visual Effects: enable and customize Liquid Glass or toggle the Home Ambient Glow.",
                "Interface & Motion: choose Floating Navigation Bar, top-bar info button, Reduce Motion and animation speed, and Overlay Appearance."
            ),
            FeatureInfoSections.whatYoullSee(
                "Clean grouped sections with dedicated editors for GS Flex, Liquid Glass, Overlay Appearance, and Language, plus a Motion & Transitions sheet."
            ),
            FeatureInfoSections.tips(
                "Reduce Motion follows your device accessibility setting automatically and can also be turned on directly inside Zenith.",
                "Open Liquid Glass or Overlay Appearance to preview changes live."
            )
        )
    )

    private val performanceCategory = FeatureInfo(
        title = "Performance",
        summary = "Balance responsiveness vs battery: preset profiles, overnight monitoring pauses, and detection tuning.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Performance Profile sets how aggressively Zenith detects app opens (higher = snappier, more battery).",
                "Unused Hours pauses monitoring overnight; Instant Detection uses the Accessibility Service for immediate checks.",
                "Custom Tuning exposes polling-delay sliders per context."
            ),
            FeatureInfoSections.whatYoullSee(
                "Selectable profile circles, unused-hours time pickers, and threshold sliders with reset buttons."
            ),
            FeatureInfoSections.tips(
                "Changes here must be applied via the floating Apply Settings button before leaving, Back is intercepted until then.",
                "If detection feels slow, raise the profile first before touching custom sliders.",
                "Enabling Instant Detection improves accuracy but asks for the accessibility service."
            )
        )
    )

    private val privacyCategory = FeatureInfo(
        title = "Privacy & Data",
        summary = "Decide what Zenith may observe, store, and include in backups, with sensitive apps excluded before processing.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Private & Hidden Apps is one sheet with two levels: Private apps are fully ignored and purged; Hidden apps remain monitored but are excluded from stats.",
                "Limited Accessibility Mode restricts the service to app-switch events only, disabling browser URL tracking and content/text inspection.",
                "Notification privacy controls exempt apps from interception and can avoid storing message titles/body text."
            ),
            FeatureInfoSections.whatYoullSee(
                "A unified Private & Hidden Apps picker with Private and Hidden tabs, both available from General Settings and Privacy.",
                "An Accessibility Mode toggle, Notification Interception controls, excluded notification apps, and a content-storage toggle.",
                "A notification privacy explainer plus a cloud/local backup summary."
            ),
            FeatureInfoSections.tips(
                "Prefer Private for banking, authenticator, health, or messaging apps; use Hidden when you only want to hide screen time without disabling monitoring.",
                "Bypass Restrictions only skip schedules, shields, and goals; those apps are still tracked. Use Private & Hidden Apps when you want an app ignored or hidden from stats.",
                "Blocking Mode can flip the list: Whitelist exempts the apps you allow, while Blacklist leaves everything allowed except the apps you pick to block.",
                "Turn off Store Notification Contents if you want interception without keeping message text.",
                "Android Auto Backup excludes the usage/notification database, but local backups you create from Data Management include it, so store them privately."
            )
        )
    )

    private val dataManagementCategory = FeatureInfo(
        title = "Data Management",
        summary = "Back up and restore your entire Zenith setup so nothing is lost between devices or reinstalls.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Auto Backup saves periodic snapshots (3–24h interval) to a folder you choose.",
                "Manual Backup exports on demand; Restore brings everything back and restarts the app."
            ),
            FeatureInfoSections.whatYoullSee(
                "Backup & Restore card with last-backup time, interval chips, and action buttons.",
                "Sync & Maintenance options like Sync on Entry."
            ),
            FeatureInfoSections.tips(
                "Pick a cloud-synced folder (e.g. Drive) as the auto-backup location for off-device safety.",
                "Restore shows a metadata confirmation sheet first, verify the date before proceeding."
            )
        )
    )

    private val developerCategory = FeatureInfo(
        title = "Developer",
        summary = "Power tools: database editor, repair utilities, live logs, onboarding triggers, and UI test harnesses.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Edits raw records (streaks, global stats), inspects the database, and runs Smart Repair.",
                "Re-runs onboarding flows and provides functional test surfaces (overlays, TTS, fonts)."
            ),
            FeatureInfoSections.whatYoullSee(
                "Database Editor, Database Records viewer, System Usage Fetch, Data Repairment entries.",
                "Live DB and Overlay log viewers plus various test launchers."
            ),
            FeatureInfoSections.tips(
                "Prefer Smart Repair over manual edits unless you know exactly what you're changing.",
                "Log viewers are invaluable when reporting bugs, attach their output."
            )
        )
    )

    private val databaseDebug = FeatureInfo(
        title = "Database Records",
        summary = "Raw view of every recorded daily usage row stored by Zenith.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists all daily usage records so you can inspect exactly what the tracker has collected."
            ),
            FeatureInfoSections.whatYoullSee(
                "The record list (with an analysing loader) and a Manage Carryover FAB for reviewing/deleting hourly carryover entries grouped by hour."
            ),
            FeatureInfoSections.tips(
                "Use this read-only inspector to sanity-check numbers seen on charts.",
                "Delete carryover entries only if you understand they affect recalculated history."
            )
        )
    )

    private val dataRepairment = FeatureInfo(
        title = "Data Repairment",
        summary = "Detects and fixes missing or inconsistent days in your usage history.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Scans history for gaps or wrong values and walks you through repairing selected days.",
                "Shows a success state when everything already looks good."
            ),
            FeatureInfoSections.whatYoullSee(
                "Either an 'All data looks good!' message or a list of repairable days.",
                "An Advanced Repair Mode switch revealing today and days that already have records."
            ),
            FeatureInfoSections.tips(
                "Run this after reinstalling the app or changing system clock settings.",
                "Advanced mode can overwrite existing records, use it only when values look clearly wrong."
            )
        )
    )

    private val systemUsageDebug = FeatureInfo(
        title = "System Usage Fetch",
        summary = "Diagnostic ground truth pulled straight from Android's UsageStatsManager using Digital Wellbeing logic.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Fetches usage events directly from the OS to compare against Zenith's own database."
            ),
            FeatureInfoSections.whatYoullSee(
                "A 'System Usage (21 Days)' chart with explanatory text about the calculation method."
            ),
            FeatureInfoSections.tips(
                "Read-only by design, nothing here modifies your data.",
                "Use it to verify whether a mismatch comes from Android itself or from Zenith's storage."
            )
        )
    )

    private val screenTimeDebug = FeatureInfo(
        title = "Usage Diagnostics",
        summary = "Comprehensive screen-time diagnostic snapshot comparing live Android UsageEvents against Zenith's stored database and background sync state.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Cross-checks today's live UsageEvents, widget total, DB TOTAL, hourly buckets, and 7-day history side by side.",
                "Detects anomalies such as screen-state mismatches, battery/alarm restrictions, OEM keyguard quirks, or DB vs Events drift.",
                "Generates a structured plain-text report you can copy or share with the developer to help diagnose inaccurate screen time."
            ),
            FeatureInfoSections.whatYoullSee(
                "Quick action buttons to Copy Report, Share, Force Re-Sync, or Refresh.",
                "A Redact App Names switch that masks installed package names as App #1, App #2 across both screenshots and copied reports.",
                "Grouped cards for Health & Today, Hourly Breakdown, 7-Day History, Top Apps, Background/Worker status, and raw event telemetry."
            ),
            FeatureInfoSections.tips(
                "Private apps are always redacted as <private> even when Redact App Names is turned off.",
                "Turn Redact App Names on to protect your app list; note that hiding package names can make app-specific or OEM filter bugs harder to pinpoint.",
                "Tap Force Re-Sync if you want to immediately rebuild today's and recent days' database records from raw system events."
            )
        )
    )

    private val fontTest = FeatureInfo(
        title = "M3 Expressive Editor",
        summary = "Variable-font playground for testing type scales, presets, and axis values.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Renders sample text and specimens at display size so typography changes can be evaluated quickly."
            ),
            FeatureInfoSections.whatYoullSee(
                "Tabs for Custom text, Scale specimens, and Presets, plus sliders for global font axes."
            ),
            FeatureInfoSections.tips(
                "Type anything in Custom to stress-test glyphs at large sizes.",
                "Presets are a fast way to A/B different axis combinations."
            )
        )
    )

    private val languageSettings = FeatureInfo(
        title = "Language",
        summary = "Choose the app language and contribute translations for languages that are not complete yet.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Switches the app between English (the built-in language) and every language installed on this device.",
                "Shows the completion percentage of each language against the strings in the current app version.",
                "Opens the translation workspace where contributors fill in missing strings."
            ),
            FeatureInfoSections.whatYoullSee(
                "A Language picker sheet listing English and installed languages with their percentages.",
                "An entry point to the translation workspace where missing strings and new languages are handled.",
                "A note about how much of the interface is already translated."
            ),
            FeatureInfoSections.tips(
                "A language below 100% after an app update simply needs the new strings filled in; existing translations are kept.",
                "Translations are stored on this device only, so back them up before reinstalling the app."
            )
        )
    )

    private val translationLanguages = FeatureInfo(
        title = "Translations",
        summary = "Your contributed languages, their progress, and the entry point to continue or submit work.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists every language stored on this device with its completion percentage for the current string catalog.",
                "Requires the language details (name, locale, translator) before strings can be edited.",
                "Provides restore, export, compile, and delete actions per language."
            ),
            FeatureInfoSections.whatYoullSee(
                "Cards with a wavy progress bar, translated/total counts, and the translator name.",
                "An Add a language sheet where installed languages resume from their percentage and new ones start at 0%.",
                "A menu with Edit details, Restore from file, Export JSON, Compile submission TXT, and Delete."
            ),
            FeatureInfoSections.tips(
                "Compile the submission TXT once a language hits 100% and attach it to a Zenith issue.",
                "Export JSON is the editable source; the bundle file backs up every language at once."
            )
        )
    )

    private val translationStrings = FeatureInfo(
        title = "Strings",
        summary = "Every string of one language, grouped by the screen it appears on.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows the catalog total, translated count, and percentage for the selected language.",
                "Groups strings into collapsible cards per screen, with a wavy progress ring per group.",
                "Filters by missing, translated, or invalid placeholders and searches keys, English, or translations."
            ),
            FeatureInfoSections.whatYoullSee(
                "A circular wavy overall progress with the language name and counts.",
                "Screen groups with icons that expand to rounded rows; tapping a row opens the editor sheet.",
                "Zen mode and Fill next empty shortcuts for working through the remaining strings."
            ),
            FeatureInfoSections.tips(
                "Zen mode serves random unfinished strings and moves to the next one after each save.",
                "Opening a language from the picker jumps straight to the first screen that still needs work."
            )
        )
    )

    private val appCategories = FeatureInfo(
        title = "App Categories",
        summary = "Organize your installed apps and websites into functional categories for clearer insights and streamlined blocking.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Categorizes apps and websites into built-in categories (Social, Productivity, Games, Entertainment, etc.) or custom user categories.",
                "Tracks categorized vs uncategorized completion percentage with a wavy progress indicator and app/website counters.",
                "Provides category filters and bulk or individual categorization options."
            ),
            FeatureInfoSections.whatYoullSee(
                "A circular wavy progress header showing your total categorization percentage and mini pills for apps, websites, and custom categories.",
                "A search bar to quickly find apps and websites.",
                "Grouped lists of your custom categories, websites, and installed apps with their assigned category chips and suggested badges."
            ),
            FeatureInfoSections.tips(
                "Tap any app or website row to open the category picker and assign it to a new category.",
                "Create custom categories using the Floating Action Button (FAB) at the bottom right.",
                "Suggested categories are automatically detected to help you categorize common apps instantly."
            )
        )
    )
}
