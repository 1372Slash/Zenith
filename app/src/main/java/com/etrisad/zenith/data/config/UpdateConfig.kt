package com.etrisad.zenith.data.config

import com.etrisad.zenith.data.remote.model.GitHubRelease

object UpdateConfig {
    const val CURRENT_UPDATE_CODENAME = "Gladiol"

    val CHANGELOG_TITLE: String
        get() = "$CURRENT_UPDATE_CODENAME Changelog"

    val FALLBACK_MAJOR_RELEASES: List<GitHubRelease> = listOf(
        GitHubRelease(
            tagName = "v1.6.4",
            name = "Zenith v1.6.4 - $CURRENT_UPDATE_CODENAME Update",
            body = "# Zenith v1.6.4\n[QOL]\n## What's New\n* ✨ Added $CURRENT_UPDATE_CODENAME major update badge and interactive changelog viewer in About.\n* 🎨 Enhanced image rendering inside changelog dialogs and bottom sheets.\n* 🚀 Improved Guided Path onboarding animations.",
            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.4",
            publishedAt = "2026-11-01T00:00:00Z",
            assets = emptyList()
        ),
        GitHubRelease(
            tagName = "v1.6.3.1",
            name = "Zenith v1.6.3.1",
            body = "# Zenith v1.6.3.1\n[Bug Fixes]\n* 🐛 Bug fixes and stability improvements.",
            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.3.1",
            publishedAt = "2026-11-01T00:00:00Z",
            assets = emptyList()
        ),
        GitHubRelease(
            tagName = "v1.6.3",
            name = "Zenith v1.6.3",
            body = "# Zenith v1.6.3\n[Performances]\n* 🚀 Performance optimizations and dependency updates.",
            htmlUrl = "https://github.com/1372Slash/Zenith/releases/tag/v1.6.3",
            publishedAt = "2026-10-28T00:00:00Z",
            assets = emptyList()
        )
    )
}
