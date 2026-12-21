#!/usr/bin/env python3
"""Offline static checks for the HomeHost Release 2 source tree."""
from pathlib import Path
import hashlib
import json
import re
import sys
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
failures = []
checks = []

def check(name, condition, detail=""):
    checks.append((name, bool(condition), detail))
    if not condition:
        failures.append(name)

# Required source files.
required = [
    "android/settings.gradle.kts",
    "android/app/build.gradle.kts",
    "android/app/src/main/AndroidManifest.xml",
    "android/app/src/main/java/com/homehost/redmipad/HostService.java",
    "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java",
    "android/app/src/main/java/com/homehost/redmipad/FileTreeAccess.java",
    "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryService.java",
    "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java",
    "android/app/src/main/java/com/homehost/redmipad/CloudflareTurnManager.java",
    "web/index.html",
    "web/app.js",
    ".github/workflows/homehost-build.yml",
    ".github/workflows/homehost-pages.yml",
    "config/firebase-web.template.js",
    "docs/architecture/README.md",
    "android/app/src/main/java/com/homehost/redmipad/SnakeEngine.java",
    "android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java",
    "android/app/src/main/java/com/homehost/redmipad/SnakeStore.java",
    "android/app/src/test/java/com/homehost/redmipad/SnakeEngineTest.java",
    "docs/architecture/GAME-SNAKE.md",
]
check("required files exist", all((ROOT / f).is_file() for f in required))
webrtc_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java").read_text()
check("WebRtcHost imports java.util.List", "import java.util.List;" in webrtc_source)
file_access_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/FileTreeAccess.java").read_text()
check("broad storage grant is checked before hosting", "Environment.isExternalStorageManager()" in file_access_source)
check("file paths are canonicalized within shared-storage root", "getCanonicalFile()" in file_access_source and "rootPath + File.separator" in file_access_source)
check("Android/data and Android/obb are explicitly excluded", "isProtectedAndroidPath" in file_access_source and '"data"' in file_access_source and '"obb"' in file_access_source)
check("browser waits for Cloudflare TURN status before ICE setup", "timeoutMs = 65000" in (ROOT / "web/app.js").read_text())

# Arcade design-system resources and palette accessibility.
required_design_docs = [
    "docs/architecture/ARCADE-DESIGN-SYSTEM.md",
    "docs/audio/SOUND-ASSET-REGISTER.md",
    "docs/audio/HAPTIC-AND-MOTION-MAP.md",
    "docs/architecture/WEB-CONTROL-PORTAL.md",
]
check("arcade design and feedback documents exist",
      all((ROOT / rel).is_file() for rel in required_design_docs))

try:
    color_root = ET.parse(ROOT / "android/app/src/main/res/values/colors.xml").getroot()
    arcade_colors = {node.get("name"): (node.text or "").strip().upper()
                     for node in color_root.findall("color")}
    required_colors = [
        "arcade_background", "arcade_surface", "arcade_ink", "arcade_ink_muted",
        "arcade_accent_primary", "arcade_accent_secondary", "arcade_state_error",
        "arcade_focus_ring", "arcade_tile_4096_background", "arcade_tile_4096_foreground",
        "arcade_tile_maze_background", "arcade_tile_maze_foreground",
        "arcade_tile_tetris_background", "arcade_tile_tetris_foreground",
        "arcade_tile_snake_background", "arcade_tile_snake_foreground",
        "arcade_tile_sudoku_background", "arcade_tile_sudoku_foreground",
        "arcade_tile_minesweeper_background", "arcade_tile_minesweeper_foreground",
        "game4096_board", "game4096_cell_outline", "game4096_cell_empty",
        "game4096_cell_2", "game4096_cell_4", "game4096_cell_8",
        "game4096_cell_16", "game4096_cell_32", "game4096_cell_64",
        "game4096_cell_128", "game4096_cell_256", "game4096_cell_512",
        "game4096_cell_1024", "game4096_cell_2048", "game4096_cell_4096",
        "snake_board_background", "snake_board_outline", "snake_grid_line",
        "snake_body", "snake_body_highlight", "snake_head", "snake_head_highlight",
        "snake_food", "snake_food_leaf", "snake_eye",
    ]
    check("required semantic arcade colour tokens exist",
          all(name in arcade_colors for name in required_colors))

    def relative_luminance(hex_color):
        rgb = [int(hex_color[i:i + 2], 16) / 255.0 for i in (1, 3, 5)]
        linear = [v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4
                  for v in rgb]
        return sum(channel * weight for channel, weight in
                   zip(linear, (0.2126, 0.7152, 0.0722)))

    def contrast_ratio(a, b):
        high, low = sorted((relative_luminance(a), relative_luminance(b)), reverse=True)
        return (high + 0.05) / (low + 0.05)

    palette_pairs = [
        ("arcade_ink", "arcade_background"),
        ("arcade_ink_muted", "arcade_background"),
        ("arcade_accent_primary", "arcade_on_accent"),
        ("arcade_accent_secondary", "arcade_on_accent"),
        ("arcade_accent_teal", "arcade_on_accent"),
        ("arcade_accent_warm", "arcade_on_accent"),
        ("arcade_state_success", "arcade_background"),
        ("arcade_state_error", "arcade_background"),
        ("arcade_focus_ring", "arcade_background"),
    ]
    palette_ok = all(
        name_a in arcade_colors and name_b in arcade_colors
        and contrast_ratio(arcade_colors[name_a], arcade_colors[name_b]) >= 4.5
        for name_a, name_b in palette_pairs
    )
    for game in ("4096", "maze", "tetris", "snake", "sudoku", "minesweeper"):
        bg, fg = f"arcade_tile_{game}_background", f"arcade_tile_{game}_foreground"
        palette_ok = palette_ok and bg in arcade_colors and fg in arcade_colors
        if bg in arcade_colors and fg in arcade_colors:
            palette_ok = palette_ok and contrast_ratio(arcade_colors[bg], arcade_colors[fg]) >= 4.5
    check("arcade text and game-tile pairs meet 4.5:1 contrast", palette_ok)
    game4096_values = ("2", "4", "8", "16", "32", "64", "128", "256",
                       "512", "1024", "2048")
    game4096_palette_ok = all(
        contrast_ratio(arcade_colors["game4096_cell_" + value], arcade_colors["arcade_ink"]) >= 4.5
        for value in game4096_values
    ) and contrast_ratio(arcade_colors["game4096_cell_4096"],
                         arcade_colors["arcade_on_accent"]) >= 4.5
    check("4096 tile value ladder meets 4.5:1 text contrast", game4096_palette_ok)
except Exception as exc:
    check("arcade colour resources parse and pass contrast checks", False, str(exc))

try:
    dimens_root = ET.parse(ROOT / "android/app/src/main/res/values/dimens.xml").getroot()
    dimens = {node.get("name"): (node.text or "").strip()
              for node in dimens_root.findall("dimen")}
    check("arcade minimum touch target is 48dp",
          dimens.get("arcade_touch_target_min") == "48dp")
    check("arcade spacing and radius tokens exist",
          all(name in dimens for name in (
              "arcade_space_1", "arcade_space_2", "arcade_space_3",
              "arcade_space_4", "arcade_space_6", "arcade_space_8",
              "arcade_radius_control", "arcade_radius_card", "arcade_radius_feature")))
except Exception as exc:
    check("arcade dimension resources parse", False, str(exc))

try:
    motion_root = ET.parse(ROOT / "android/app/src/main/res/values/integers.xml").getroot()
    motion = {node.get("name"): int((node.text or "").strip())
              for node in motion_root.findall("integer")}
    expected_motion = {
        "arcade_motion_micro_ms": 100,
        "arcade_motion_short_ms": 150,
        "arcade_motion_standard_ms": 200,
        "arcade_motion_container_ms": 250,
        "arcade_motion_large_ms": 300,
        "arcade_motion_emphasized_ms": 350,
    }
    check("arcade motion duration tokens match the design scale",
          all(motion.get(key) == value for key, value in expected_motion.items()))
except Exception as exc:
    check("arcade motion resources parse", False, str(exc))

# Sound asset entries must carry a licence statement and source references.
try:
    sound_register = (ROOT / "docs/audio/SOUND-ASSET-REGISTER.md").read_text()
    haptic_map = (ROOT / "docs/audio/HAPTIC-AND-MOTION-MAP.md").read_text()
    check("sound candidate register records CC0 and individual source links",
          "CC0 1.0" in sound_register and "freesound.org/people/GameAudio/sounds/" in sound_register)
    check("sound register distinguishes owner-approved source selection from runtime validation",
          "owner-approved" in sound_register.lower()
          and "CC0 1.0" in sound_register
          and "Runtime music integration and device acceptance" in sound_register
          and "target-device playback" in sound_register.lower())
    music_candidates = (
        ("Quiet Gears", "yema7582.itch.io/tiny-puzzle-bgm-vol1"),
        ("Moonwell Glade", "sheetwise.itch.io/rune-halls-bgm-loops"),
        ("Peak Performance", "not-jam.itch.io/not-jam-music-pack-2"),
        ("Harmony in the Mists", "opengameart.org/content/harmony-in-the-mists"),
        ("Slow Stride", "opengameart.org/content/slow-stride"),
        ("Dark Woods Loop", "opengameart.org/content/dark-woods-loop"),
    )
    music_sources = [source for _, source in music_candidates]
    check("six games have six distinct provisional BGM sources",
          all(track in sound_register and source in sound_register
              for track, source in music_candidates)
          and len(set(music_sources)) == 6
          and "different source/creator" in sound_register
          and "Give Music its own volume control" in sound_register)
    check("Nerds Only themes have separate touch/loading SFX sources",
          "lowbitlab-retrofx.itch.io/sci-fi-ui-hologram-sounds" in sound_register
          and "eightlanesco.itch.io/bubble-mallet-ui-sfx" in sound_register
          and "J.A.R.V.I.S." in sound_register and "Cute Mode" in sound_register)
    check("haptic specification prefers permission-free View feedback",
          "performHapticFeedback" in haptic_map and "VIBRATE" in haptic_map)
    check("J.A.R.V.I.S. and Cute Mode have separate loading-sound contracts",
          "power-core" in haptic_map and "music-box" in haptic_map
          and "pitch, tempo or volume changes" in haptic_map)

    portal_doc = (ROOT / "docs/architecture/WEB-CONTROL-PORTAL.md").read_text()
    check("third-phone portal plan preserves Firebase/WebRTC and J.A.R.V.I.S.-only UX",
          all(term in portal_doc for term in (
              "Firebase Authentication", "WebRTC", "CloudflareTurnManager.java",
              "J.A.R.V.I.S.-only", "controller client", "both Android phones")))
except Exception as exc:
    check("sound and haptic specifications parse", False, str(exc))

# Protected Nerds Only themes must have their own CC0 touch and entry resources.
try:
    theme_manifest = json.loads((ROOT / "assets/audio/theme-sfx/manifest.json").read_text())
    theme_assets = theme_manifest.get("assets", [])
    expected_theme_ids = {
        "jarvis_tap", "jarvis_select", "jarvis_boot",
        "mochi_tap", "mochi_welcome", "mochi_sparkle",
    }
    theme_by_id = {item.get("id"): item for item in theme_assets}
    check("theme SFX manifest has exactly six unique independent assets",
          len(theme_assets) == 6 and set(theme_by_id) == expected_theme_ids)
    for asset in theme_assets:
        asset_path = ROOT / asset["path"]
        data = asset_path.read_bytes()
        git_blob_sha1 = hashlib.sha1(
            b"blob " + str(len(data)).encode("ascii") + b"\0" + data
        ).hexdigest()
        check(f"theme SFX bytes and Git blob identity validate: {asset['id']}",
              len(data) == asset["bytes"]
              and git_blob_sha1 == asset["git_blob_sha1"]
              and asset["license"] == "CC0 1.0"
              and asset["source_url"].startswith("https://"))
        if asset["format"] == "ogg":
            signature_ok = data.startswith(b"OggS")
        elif asset["format"] == "mp3":
            signature_ok = data.startswith(b"ID3") or (
                len(data) > 1 and data[0] == 0xFF and (data[1] & 0xE0) == 0xE0
            )
        else:
            signature_ok = False
        check(f"theme SFX media signature validates: {asset['id']}", signature_ok)

    jarvis_audio = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisThemeAudio.java").read_text()
    mochi_audio = (ROOT / "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiThemeAudio.java").read_text()
    entry_audio = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/ThemeEntryAudio.java").read_text()
    jarvis_dashboard = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java").read_text()
    mochi_dashboard = (ROOT / "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java").read_text()
    warp_dialog = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/WarpDriveDialog.java").read_text()
    mochi_entry = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/MochiEntryDialog.java").read_text()
    settings_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    check("J.A.R.V.I.S. and Cute Mode use separate SoundPool controllers",
          "R.raw.jarvis_tap" in jarvis_audio and "R.raw.jarvis_select" in jarvis_audio
          and "R.raw.mochi_tap" in mochi_audio
          and "MochiAudioController" not in jarvis_audio + mochi_audio
          and "AudioAttributes.USAGE_GAME" in jarvis_audio
          and "AudioAttributes.USAGE_GAME" in mochi_audio
          and "AudioAttributes.USAGE_GAME" in entry_audio)
    check("theme SFX obey global mute and the Nerds Only feedback slider",
          all(term in jarvis_audio + mochi_audio + entry_audio
              for term in ('"master_mute"', '"nerds_feedback"', '"mochi_hub_settings"')))
    check("theme touches and navigation have live click feedback",
          all(term in jarvis_dashboard for term in ("playThemeTap()", "playThemeSelect()"))
          and "playThemeTap()" in mochi_dashboard)
    check("theme boot and cute welcome sequences start from their entry transitions",
          "ThemeEntryAudio.playJarvisStartup(activity)" in warp_dialog
          and "ThemeEntryAudio.playMochiStartup(activity, reducedMotion)" in mochi_entry
          and "R.raw.jarvis_boot" in entry_audio
          and "R.raw.mochi_welcome" in entry_audio
          and "R.raw.mochi_sparkle" in entry_audio)
    check("Nerds Only feedback setting describes the actual theme audio",
          "Live volume for J.A.R.V.I.S. and Cute Mode touch and entry sounds." in settings_catalog)
    access_source = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/NerdsOnlyAccess.java").read_text()
    check("theme settings and dashboards expose media-volume hardware control",
          "setVolumeControlStream(AudioManager.STREAM_MUSIC)" in access_source
          and "setVolumeControlStream(AudioManager.STREAM_MUSIC)" in jarvis_dashboard
          and "setVolumeControlStream(AudioManager.STREAM_MUSIC)" in mochi_dashboard)
    notices_text = (ROOT / "assets/audio/theme-sfx/THIRD-PARTY-NOTICES.md").read_text()
    check("third-party theme audio notices retain Freesound, Kenney and CC-BY attribution",
          "KorgStrings001.aif" in notices_text and "CC BY 4.0" in notices_text)
except Exception as exc:
    check("Nerds Only theme audio resources validate", False, str(exc))


# Goal 03 vector artwork and home composition checks.
try:
    arcade_assets = ROOT / "docs/assets/arcade"
    expected_svg = ["identity-sheet.svg", "home-concepts.svg"]
    for filename in expected_svg:
        asset_path = arcade_assets / filename
        if not asset_path.is_file():
            raise FileNotFoundError(str(asset_path))
        root = ET.parse(asset_path).getroot()
        if root.tag.split("}")[-1] != "svg" or not root.get("viewBox"):
            raise ValueError(f"{filename} is not a scalable SVG with a viewBox")
        if root.find(".//{http://www.w3.org/2000/svg}script") is not None:
            raise ValueError(f"{filename} contains script content")
    identity_root = ET.parse(arcade_assets / "identity-sheet.svg").getroot()
    ids = {node.get("id") for node in identity_root.iter() if node.get("id")}
    expected_ids = {"mochi-mascot", "game-4096", "game-maze", "game-tetris",
                    "game-snake", "game-sudoku", "game-minesweeper", "settings-gear"}
    check("Goal 03 mascot, six game icons and Settings vector symbols exist",
          expected_ids.issubset(ids))
    design_handoff = (ROOT / "docs/architecture/ARCADE-MASCOT-AND-HOME.md").read_text()
    check("Goal 03 handoff defines vector assets and responsive breakpoints",
          all(term in design_handoff for term in (
              "identity-sheet.svg", "home-concepts.svg", "320–599dp",
              "Tablet landscape", "Settings")))
except Exception as exc:
    check("Goal 03 vector artwork and handoff validate", False, str(exc))

# Goal 04 Android arcade shell, navigation and launcher integration.
goal04_required = [
    "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java",
    "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java",
    "android/app/src/main/java/com/homehost/redmipad/ArcadeNavigator.java",
    "android/app/src/test/java/com/homehost/redmipad/ArcadeNavigatorTest.java",
    "android/app/src/main/res/drawable/ic_mochi_mascot.xml",
    "android/app/src/main/res/drawable/ic_mochi_launcher_foreground.xml",
    "android/app/src/main/res/drawable/ic_mochi_launcher_monochrome.xml",
    "android/app/src/main/res/drawable/ic_settings_gear.xml",
    "android/app/src/main/res/drawable/ic_game_4096.xml",
    "android/app/src/main/res/drawable/ic_game_maze.xml",
    "android/app/src/main/res/drawable/ic_game_tetris.xml",
    "android/app/src/main/res/drawable/ic_game_snake.xml",
    "android/app/src/main/res/drawable/ic_game_sudoku.xml",
    "android/app/src/main/res/drawable/ic_game_minesweeper.xml",
    "android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml",
    "android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml",
    "docs/architecture/ARCADE-SHELL-AND-NAVIGATION.md",
]
check("Goal 04 shell, route tests and Android vector assets exist",
      all((ROOT / rel).is_file() for rel in goal04_required))
try:
    arcade_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    component_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text()
    navigator_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeNavigator.java").read_text()
    navigation_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/ArcadeNavigatorTest.java").read_text()
    shell_contract = (ROOT / "docs/architecture/ARCADE-SHELL-AND-NAVIGATION.md").read_text()
    check("arcade shell contains all six typed destinations",
          all(game in navigator_source for game in (
              "GAME_4096", "MAZE", "TETRIS", "SNAKE", "SUDOKU", "MINESWEEPER")))
    check("shared arcade component kit provides text, surfaces, ripple, icon actions and game tiles",
          all(term in component_source for term in (
              "public static TextView text(", "public static GradientDrawable roundedSurface(",
              "public static RippleDrawable ripple(", "public static FrameLayout iconAction(",
              "public static FrameLayout gameTile("))
          and "ArcadeComponents.gameTile" in arcade_activity
          and "ArcadeComponents.iconAction" in arcade_activity)
    check("tablet arcade game labels use the approved larger text size",
          "widthDp >= 600 ? 20 : 18" in arcade_activity)
    check("shell routes honestly hand off unimplemented games and Settings",
          "game milestone" in arcade_activity and "Goal 05" in arcade_activity
          and "not simulated" in arcade_activity)
    check("route stack covers root, settings, game identity and duplicate routes",
          all(term in navigation_tests for term in (
              "homeIsTheUnpoppableRoot", "settingsReturnsToThePreviousScreen",
              "gameRoutesKeepTheirIdentityAcrossBackNavigation",
              "explicitReturnHomeClearsThePreviousStack",
              "duplicateNavigationDoesNotCreateAnExtraHistoryEntry")))
    check("Goal 04 handoff documents the scope and future boundaries",
          all(term in shell_contract for term in (
              "ArcadeNavigator", "Goal 05", "Goals 06–11",
              "non-exported", "third-phone", "adaptive icon")))
except Exception as exc:
    check("Goal 04 shell source and handoff validate", False, str(exc))

# Goal 05 nested Settings experience and arcade character refinement.
goal05_required = [
    "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java",
    "android/app/src/main/java/com/homehost/redmipad/SettingsNavigator.java",
    "android/app/src/main/java/com/homehost/redmipad/SettingsStore.java",
    "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java",
    "android/app/src/test/java/com/homehost/redmipad/SettingsNavigatorTest.java",
    "android/app/src/test/java/com/homehost/redmipad/SettingsStoreTest.java",
    "android/app/src/test/java/com/homehost/redmipad/SettingsCatalogTest.java",
    "android/app/src/main/res/drawable/ic_settings_back.xml",
    "android/app/src/main/res/drawable/ic_settings_display.xml",
    "android/app/src/main/res/drawable/ic_settings_accessibility.xml",
    "android/app/src/main/res/drawable/ic_settings_sound.xml",
    "android/app/src/main/res/drawable/ic_settings_games.xml",
    "android/app/src/main/res/drawable/ic_settings_saves.xml",
    "android/app/src/main/res/drawable/ic_settings_notifications.xml",
    "android/app/src/main/res/drawable/ic_settings_assets.xml",
    "android/app/src/main/res/drawable/ic_settings_support.xml",
    "android/app/src/main/res/drawable/ic_settings_lock.xml",
    "android/app/src/main/res/drawable/ic_mochi_sparkle.xml",
    "docs/architecture/SETTINGS-EXPERIENCE.md",
]
check("Goal 05 nested Settings, preference tests and icon family exist",
      all((ROOT / rel).is_file() for rel in goal05_required))
try:
    settings_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    settings_nav = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsNavigator.java").read_text()
    settings_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsStore.java").read_text()
    settings_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    arcade_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    settings_spec = (ROOT / "docs/architecture/SETTINGS-EXPERIENCE.md").read_text()
    check("Settings catalog includes all eight ordinary categories",
          all('new Category("' + key + '"' in settings_catalog for key in (
              "display", "accessibility", "sound", "games", "saves",
              "notifications", "assets", "support")))
    check("Settings search, nested detail pages and route restoration are wired",
          "renderLandingResults" in settings_activity
          and "SettingsNavigator.Route.detail" in settings_activity
          and "snapshotHistory" in settings_nav
          and "restore(" in settings_nav
          and "saveCurrentPosition" in settings_activity)
    check("Settings preferences persist in their own local store",
          '"mochi_hub_settings"' in settings_store
          and "resetOrdinaryPreferences" in settings_store
          and "SecretStore" in settings_store)
    check("live accessibility preferences are applied to the arcade shell",
          "SettingsStore.textScale(this)" in arcade_activity
          and "SettingsStore.reducedMotion(this)" in arcade_activity
          and "SettingsStore.performTapHaptic" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text())
    check("Settings launches the protected Nerds Only gate rather than a handoff placeholder",
          "bindNerdsAccess" in settings_activity
          and "NerdsOnlyAccess.bindToSettingsRow" in settings_activity
          and "launchNerdsTheme" in settings_activity
          and "implemented in a later milestone" not in settings_activity)
    check("arcade home uses the compact Mochi presence instead of the old promotional panel",
          "buildMochiHomePresence" in arcade_activity
          and "MOCHI'S THOUGHT" in arcade_activity
          and "A little play break?" not in arcade_activity
          and "ic_mochi_sparkle" in arcade_activity)
    home_content = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiHomeContent.java").read_text()
    home_content_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiHomeContentTest.java").read_text()
    home_comments = [
        line.strip().strip(",").strip('"')
        for line in home_content.splitlines()
        if line.strip().startswith('"') and line.strip().endswith('",')
    ]
    check("Mochi home has 40–60 curated comments with recent-line avoidance",
          40 <= len(home_comments) <= 60
          and len(set(home_comments)) == len(home_comments)
          and "RECENT_COUNT = 3" in home_content
          and "selectionAvoidsTheThreeMostRecentComments" in home_content_test)
    check("home invitation bell toggles one-game state with accessibility feedback",
          "MochiHomeContent.toggleNextGameInvitation(this)" in arcade_activity
          and "consumeNextGameInvitation(Context context)" in home_content
          and "Invite Mochi to the next game." in arcade_activity
          and "Mochi is invited to the next game. Tap to cancel." in arcade_activity)
    check("Mochi invitation bell vector resources parse",
          all((ROOT / rel).is_file()
              and ET.parse(ROOT / rel).getroot().tag.endswith("vector")
              for rel in (
                  "android/app/src/main/res/drawable/ic_mochi_invite_bell.xml",
                  "android/app/src/main/res/drawable/ic_mochi_invite_bell_active.xml")))
    check("Settings specification records persistence and explicit feature boundaries",
          all(term in settings_spec for term in (
              "eight ordinary categories", "mochi_hub_settings", "Goal 12",
              "audio channel", "search", "scroll position")))
except Exception as exc:
    check("Goal 05 Settings source and specification validate", False, str(exc))

# Goals 12–14: production Nerds Only gate and the two complete theme routes.
goal12_required = [
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/NerdsOnlyAccess.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PasscodeStore.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinVerifier.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinAttemptLimiter.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/ThemeChoiceDialog.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/WarpDriveDialog.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/MochiEntryDialog.java",
    "workbench/nerds-only/device-status/src/main/java/com/homehost/nerdsonly/status/DeviceStatusRegistry.java",
    "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java",
    "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java",
    "workbench/nerds-only/jarvis-theme/src/main/AndroidManifest.xml",
    "workbench/nerds-only/cute-theme/src/main/AndroidManifest.xml",
]
check("Goals 12–14 access and theme source files exist",
      all((ROOT / rel).is_file() for rel in goal12_required))
try:
    settings_gradle = (ROOT / "android/settings.gradle.kts").read_text()
    app_gradle = (ROOT / "android/app/build.gradle.kts").read_text()
    settings_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    gate = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/NerdsOnlyAccess.java").read_text()
    pin = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinVerifier.java").read_text()
    jarvis = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java").read_text()
    mochi = (ROOT / "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java").read_text()
    mochi_entry = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/MochiEntryDialog.java").read_text()
    feature_manifest = (ROOT / "workbench/nerds-only/feature/src/main/AndroidManifest.xml").read_text()
    jarvis_manifest = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/AndroidManifest.xml").read_text()
    mochi_manifest = (ROOT / "workbench/nerds-only/cute-theme/src/main/AndroidManifest.xml").read_text()

    check("production Android includes all Nerds Only modules",
          all(f'"{module}"' in settings_gradle for module in (
              ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi", ":device-status"))
          and all(f'implementation(project("{module}"))' in app_gradle for module in (
              ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi", ":device-status")))
    check("real Settings row opens the passcode gate and selected dashboard",
          "NerdsOnlyAccess.bindToSettingsRow" in settings_activity
          and "JarvisDashboardActivity.class" in settings_activity
          and "MochiDashboardActivity.class" in settings_activity
          and "implemented in a later milestone" not in settings_activity)
    check("passcode verifier uses salted PBKDF2-HMAC-SHA256 with a constant-time compare",
          "PBKDF2WithHmacSHA256" in pin and "PBKDF2_ITERATIONS = 210_000" in pin
          and "MessageDigest.isEqual" in pin and "SALT_LENGTH_BYTES = 16" in pin)
    check("theme choice runs before a theme-specific entry transition",
          gate.index("ThemeChoiceDialog chooser") < gate.index("new WarpDriveDialog")
          and gate.index("new WarpDriveDialog") < gate.index("new MochiEntryDialog"))
    check("both theme Activities are non-exported",
          'android:exported="false"' in jarvis_manifest
          and 'android:exported="false"' in mochi_manifest)
    check("J.A.R.V.I.S. provides the same six workspaces",
          all(f"Page.{name}" in jarvis for name in ("CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS")))
    check("Mochi provides the same six workspaces in the same route order",
          all(f"Page.{name}" in mochi for name in ("CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"))
          and "addNavItem(Page.CORE" in mochi
          and "addNavItem(Page.SYSTEMS" in mochi)
    check("Mochi Notes are folder-granted, read-only and on-demand",
          "ACTION_OPEN_DOCUMENT_TREE" in mochi
          and "NotesAccessRegistry.addFolderGrant" in mochi
          and "NotesAccessRegistry.readNote" in mochi
          and "setTextIsSelectable(true)" in mochi
          and "no create, edit or delete path" in mochi.lower())
    check("Mochi diagnostics explicitly distinguish unavailable features",
          "buildSystems" in mochi
          and "Full messaging" in mochi
          and "Screen sharing" in mochi
          and "Remote input" in mochi
          and "Not implemented" in mochi)
    check("Mochi has an independent reduced-motion sparkle entrance",
          "new MochiEntryDialog" in gate and "reducedMotion ? 140L" in mochi_entry
          and "drawSparkle" in mochi_entry)
    check("both dashboards mark stale device reports as not live",
          "snapshot.getDevices().isCurrent()" in jarvis
          and "snapshot.getDevices().isCurrent()" in mochi)
    check("Nerds Only module manifests do not export dashboard Activities",
          'android:exported="false"' in jarvis_manifest
          and 'android:exported="false"' in mochi_manifest)
    check("preview app is not included in production app module graph",
          ":preview" not in settings_gradle and "project(\"preview\")" not in app_gradle)
except Exception as exc:
    check("Goals 12–14 production integration and parity validate", False, str(exc))

# XML and JSON validity.
try:
    manifest = ET.parse(ROOT / "android/app/src/main/AndroidManifest.xml").getroot()
    check("Android manifest XML parses", True)
except Exception as exc:
    manifest = None
    check("Android manifest XML parses", False, str(exc))
for rel in ["database.rules.json", "firebase.json"]:
    try:
        json.loads((ROOT / rel).read_text())
        check(f"{rel} parses", True)
    except Exception as exc:
        check(f"{rel} parses", False, str(exc))

# Manifest declarations are important for Android 14 behavior.
if manifest is not None:
    ns = "{http://schemas.android.com/apk/res/android}"
    permissions = {e.get(ns + "name") for e in manifest.findall("uses-permission")}
    check("camera and microphone permissions declared", {"android.permission.CAMERA", "android.permission.RECORD_AUDIO"}.issubset(permissions))
    check("MANAGE_EXTERNAL_STORAGE declared", "android.permission.MANAGE_EXTERNAL_STORAGE" in permissions)
    app = manifest.find("application")
    services = {e.get(ns + "name"): e for e in app.findall("service")}
    notification = services.get(".NotificationHistoryService")
    check("Notification Listener is exported with system binding permission",
          notification is not None
          and notification.get(ns + "exported") == "true"
          and notification.get(ns + "permission") == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE")
    host = services.get(".HostService")
    check("HostService declares dataSync/camera/microphone FGS types",
          host is not None and host.get(ns + "foregroundServiceType") == "dataSync|camera|microphone")
    activities = {e.get(ns + "name"): e for e in app.findall("activity")}
    launcher = activities.get(".ArcadeActivity")
    legacy_console = activities.get(".MainActivity")
    launcher_filter = launcher.find("intent-filter") if launcher is not None else None
    launcher_actions = {node.get(ns + "name") for node in launcher_filter.findall("action")} if launcher_filter is not None else set()
    launcher_categories = {node.get(ns + "name") for node in launcher_filter.findall("category")} if launcher_filter is not None else set()
    check("Mochi Hub arcade is the exported launcher Activity",
          launcher is not None and launcher.get(ns + "exported") == "true"
          and "android.intent.action.MAIN" in launcher_actions
          and "android.intent.category.LAUNCHER" in launcher_categories)
    check("legacy host console remains non-exported",
          legacy_console is not None and legacy_console.get(ns + "exported") == "false"
          and legacy_console.find("intent-filter") is None)
    check("application launcher uses Mochi Hub adaptive icons",
          app.get(ns + "icon") == "@mipmap/ic_launcher"
          and app.get(ns + "roundIcon") == "@mipmap/ic_launcher_round"
          and app.get(ns + "label") == "Mochi Hub")
    settings_activity = activities.get(".SettingsActivity")
    check("ordinary Settings Activity is internal and non-exported",
          settings_activity is not None
          and settings_activity.get(ns + "exported") == "false"
          and settings_activity.find("intent-filter") is None)

# HTML-to-JS selector consistency.
html = (ROOT / "web/index.html").read_text()
js = (ROOT / "web/app.js").read_text()
html_ids = set(re.findall(r'\bid="([^"]+)"', html))
js_ids = set(re.findall(r'\$\("([A-Za-z0-9_-]+)"\)', js))
check("all JavaScript ID selectors exist in dashboard HTML", js_ids.issubset(html_ids),
      "Missing: " + ", ".join(sorted(js_ids - html_ids)))

# Quota guard must be a literal, and errors must fail closed.
turn = (ROOT / "android/app/src/main/java/com/homehost/redmipad/CloudflareTurnManager.java").read_text()
webrtc = (ROOT / "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java").read_text()
check("250 GB decimal monthly cutoff present", "250_000_000_000L" in turn)
check("TURN analytics query uses egressBytes", "egressBytes" in turn and "callsTurnUsageAdaptiveGroups" in turn)
check("TURN usage errors fail closed", "Refusing to assume zero usage" in turn and "blockTurn(" in webrtc)
check("app uses temporary Cloudflare credentials", "generate-ice-servers" in turn and "CREDENTIAL_TTL_SECONDS" in turn)
check("notification history is encrypted and bounded", "SecretStore.encrypt" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text()
      and "MAX_ROWS = 3000" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text())

# Expected placeholders must remain visible until the owner adds their own project config.
config = (ROOT / "config/firebase-web.template.js").read_text()
check("Firebase browser config is a placeholder template", "REPLACE_WITH_FIREBASE_WEB_API_KEY" in config)

# YAML parse. PyYAML is optional; if absent the GitHub Actions runner will parse the real files.
try:
    import yaml
    for rel in [".github/workflows/homehost-build.yml", ".github/workflows/homehost-pages.yml"]:
        try:
            yaml.safe_load((ROOT / rel).read_text())
            check(f"{rel} YAML parses", True)
        except Exception as exc:
            check(f"{rel} YAML parses", False, str(exc))
except ImportError:
    check("PyYAML available for workflow parse", False, "Install PyYAML to run the optional YAML check.")

# Mochi's randomized cold-start welcome: phrase safety, no-repeat selection and animation assets.
welcome_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomePhrases.java").read_text()
welcome_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
welcome_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomePhrasesTest.java").read_text()
welcome_phrases = re.findall(r'^\s*"([^"\n]*)",?$', welcome_source, re.MULTILINE)
private_area_terms = re.compile(
    r'\b(messages?|chats?|calls?|camera|microphones?|devices?|files?|storage|'
    r'notifications?|pair(?:ing)?|connect(?:ion|ed)?|remote|host|network|'
    r'nerds?|monitor(?:ing)?|transfers?|accounts?|passwords?|security|recordings?)\b',
    re.IGNORECASE)
check("Mochi greeting bank contains 200–300 unique phrases",
      200 <= len(welcome_phrases) <= 300 and len(set(welcome_phrases)) == len(welcome_phrases))
check("Mochi greeting copy excludes private/control feature terms",
      all(not private_area_terms.search(phrase) for phrase in welcome_phrases))
check("Mochi greeting selection prevents consecutive repeats",
      "chooseIndex(previous, PHRASES.length" in welcome_source
      and "selected++" in welcome_source
      and "nextLaunchNeverRepeatsTheImmediatelyPreviousPhrase" in welcome_test)
check("Mochi welcome is cold-start-only and respects reduced motion",
      "showStartupWelcome();" in welcome_activity
      and "SettingsStore.reducedMotion(this)" in welcome_activity
      and "shouldAnimateWelcome()" in welcome_activity)
welcome_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomeTiming.java").read_text()
welcome_timing_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomeTimingTest.java").read_text()
welcome_prep_path = ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeStartupPreparation.java"
welcome_prep = welcome_prep_path.read_text() if welcome_prep_path.is_file() else ""
check("Mochi startup uses the staged 10.3-second schedule",
      "PREPARATION_MS = 3200L" in welcome_timing
      and "GREETING_HOLD_MS = 4800L" in welcome_timing
      and "LOOK_PAUSE_MS = 800L" in welcome_timing
      and "WINK_HOLD_MS = 900L" in welcome_timing
      and "EXIT_FADE_MS = 600L" in welcome_timing
      and "MINIMUM_TOTAL_MS = 10_300L" in welcome_timing)
check("Mochi stays open-eyed through the greeting and winks only after the look pause",
      welcome_activity.find("mascot.setImageResource(R.drawable.ic_mochi_mascot)")
          < welcome_activity.find("mascot.setImageResource(R.drawable.ic_mochi_wink)")
      and "beginMochiLookPause(" in welcome_activity
      and "startMochiWink(overlay, mascotDisc, mascot)" in welcome_activity
      and "MochiWelcomeTiming.GREETING_HOLD_MS" in welcome_activity
      and "MochiWelcomeTiming.LOOK_PAUSE_MS" in welcome_activity
      and "MochiWelcomeTiming.WINK_HOLD_MS" in welcome_activity)
check("Mochi startup timing tests verify every beat and the 10-second total",
      "openEyedPreparationFinishesBeforeTheGreetingAppears" in welcome_timing_test
      and "greetingGetsAFullReadingWindowBeforeTheLookPause" in welcome_timing_test
      and "winkIsTheLastCharacterBeatBeforeTheHomeTransition" in welcome_timing_test
      and "bothMotionModesKeepTheTenSecondSequenceDuration" in welcome_timing_test
      and "PREPARATION_MS + GREETING_HOLD_MS + LOOK_PAUSE_MS" in welcome_timing
      and "return fadeStartMs() + EXIT_FADE_MS;" in welcome_timing
      and "MochiWelcomeTiming.EXIT_FADE_MS" in welcome_activity)
check("Mochi startup remains cold-start-only and honors Reduced Motion",
      "showStartupWelcome();" in welcome_activity
      and "SettingsStore.reducedMotion(this)" in welcome_activity
      and "shouldAnimateWelcome()" in welcome_activity
      and "savedInstanceState == null" in welcome_activity)
check("Mochi greeting is announced only when revealed and hides the home until exit",
      "speech.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)" in welcome_activity
      and "composition.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO)" in welcome_activity
      and "View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS" in welcome_activity)
check("startup warm-up is local-only, asynchronous and never starts protected services",
      welcome_prep_path.is_file()
      and "ArcadeStartupPreparation.start(getApplicationContext())" in welcome_activity
      and 'new Thread(' in welcome_prep
      and "SettingsStore.getTextSize(context)" in welcome_prep
      and 'SettingsCatalog.gamePreferences("4096")' in welcome_prep
      and "Game4096Store.bestScore(context)" in welcome_prep
      and "MochiWelcomePhrases.phraseCount()" in welcome_prep
      and "FirebaseRuntime.getApp" not in welcome_prep
      and "HostService" not in welcome_prep
      and "CAMERA" not in welcome_prep
      and "RECORD_AUDIO" not in welcome_prep
      and "MANAGE_EXTERNAL_STORAGE" not in welcome_prep)

check("Mochi welcome wink and speech-tail vector assets parse",
      all((ROOT / rel).is_file() and ET.parse(ROOT / rel).getroot().tag.endswith("vector")
          for rel in (
              "android/app/src/main/res/drawable/ic_mochi_wink.xml",
              "android/app/src/main/res/drawable/ic_mochi_speech_tail.xml")))
check("Mochi welcome phrase safety tests are present",
      "greetingCopyDoesNotMentionPrivateAppCapabilities" in welcome_test
      and "phraseBankContainsBetweenTwoHundredAndThreeHundredUniqueLines" in welcome_test)

# Premium arcade game marks: every game uses a valid layered vector drawable.
game_art_paths = [
    "android/app/src/main/res/drawable/ic_game_4096.xml",
    "android/app/src/main/res/drawable/ic_game_maze.xml",
    "android/app/src/main/res/drawable/ic_game_tetris.xml",
    "android/app/src/main/res/drawable/ic_game_snake.xml",
    "android/app/src/main/res/drawable/ic_game_sudoku.xml",
    "android/app/src/main/res/drawable/ic_game_minesweeper.xml",
]
game_art_valid = True
game_art_details = []
for rel in game_art_paths:
    try:
        root = ET.parse(ROOT / rel).getroot()
        valid = root.tag == "vector" and len(root.findall("path")) >= 6
        game_art_valid = game_art_valid and valid
        game_art_details.append(f"{rel}: {len(root.findall('path'))} layers")
    except (ET.ParseError, OSError) as exc:
        game_art_valid = False
        game_art_details.append(f"{rel}: {exc}")
check("six premium arcade game marks are valid layered vector assets",
      game_art_valid, "; ".join(game_art_details))

# Goal 06 — isolated, playable 4096 game module.
goal06_required = [
    "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java",
    "android/app/src/main/java/com/homehost/redmipad/Game4096Store.java",
    "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java",
    "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java",
    "docs/architecture/GAME-4096.md",
]
check("Goal 06 game engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in goal06_required))
try:
    game_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java").read_text()
    game_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Store.java").read_text()
    game_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java").read_text()
    game_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    game_settings = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    game_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    game_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java").read_text()
    game_spec = (ROOT / "docs/architecture/GAME-4096.md").read_text()
    check("4096 engine defines a 4x4 board and a 4096 target",
          "SIZE = 4" in game_engine and "TARGET = 4096L" in game_engine)
    check("4096 merges each destination tile at most once and ignores no-op moves",
          "alreadyMerged" in game_engine and "boardsEqual(before.board, board)" in game_engine
          and "if (boardsEqual(before.board, board)) return false;" in game_engine)
    check("4096 spawns only after a changed move and supports four difficulty rates",
          "spawnTile();" in game_engine
          and "fourTileChanceForDifficulty" in game_engine
          and "return 20;" in game_engine and "return 10;" in game_engine and "return 5;" in game_engine)
    check("4096 has target pause/continue, game-over and one-step undo states",
          "continueAfterWin" in game_engine and "updateGameOver" in game_engine
          and "undoSnapshot" in game_engine and "public boolean undo()" in game_engine)
    check("4096 has a versioned, validated local save representation",
          "4096v1" in game_engine and "parseBoard" in game_engine
          and "powers of two" in game_engine.lower())
    check("4096 active board has a dedicated store and respects global automatic saves",
          '"mochi_4096_game"' in game_store
          and "SettingsStore.AUTO_SAVE" in game_store
          and "KEY_BEST_SCORE" in game_store
          and "loadSavedGame" in game_store)
    check("4096 is touch-swipe controlled with no visible pad or keyboard movement",
          "handleSwipe" in game_screen
          and "Math.min(pageWidthDp, 520)" in game_screen
          and "buildMovementPanel" not in game_screen
          and "GridLayout" not in game_screen
          and "KeyEvent" not in game_screen
          and "ACCESSIBILITY_MOVE_LEFT" in game_screen
          and "Swipe in any direction" in game_screen)
    check("4096 integrates the shared floating Mochi companion rather than a static card",
          "new MochiCompanionView" in game_screen
          and "MochiCompanionView.Placement.LOWER_DOCK" in game_screen
          and "MochiCompanionBrain.Game.NUMBER_GARDEN" in game_screen
          and "showCompanionReaction" in game_screen
          and "MOCHI'S NUMBER GARDEN" in game_screen
          and "buildCompanionCard" not in game_screen)
    check("4096 board accessibility retains directional actions without visible arrow controls",
          "configureBoardAccessibility" in game_screen
          and "buildBoardAccessibilityDescription" in game_screen
          and "Move tiles up" in game_screen
          and "Move tiles right" in game_screen)
    arcade_components = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text()
    check("Arcade tiles and icon actions install the shared tactile press motion",
          "installPressMotion(tile, context)" in arcade_components
          and "installPressMotion(action, context)" in arcade_components
          and "PathInterpolator(0.2f, 0f, 0f, 1f)" in arcade_components)
    check("Route transitions use a fluid enter/exit transform and respect Reduced Motion",
          "PathInterpolator(0.2f, 0f, 0f, 1f)" in game_activity
          and "setTranslationY(dp(10))" in game_activity
          and "SettingsStore.reducedMotion(this)" in game_activity)
    check("4096 UI uses the semantic tile-value ladder and score ribbon",
          all(("game4096_cell_" + suffix) in game_screen for suffix in (
              "empty", "2", "4", "8", "16", "32", "64", "128",
              "256", "512", "1024", "2048", "4096"))
          and "PERSONAL BEST" in game_screen
          and "buildBoardHeading" in game_screen)
    check("4096 screen respects reduced motion and haptic preferences",
          "SettingsStore.reducedMotion(activity)" in game_screen
          and "SettingsStore.performTapHaptic" in game_screen
          and 'gameKey("4096", "animations")' in game_screen)
    check("4096 is wired only to its existing typed arcade game route",
          "route.game() == ArcadeNavigator.GameId.GAME_4096" in game_activity
          and "new Game4096Screen" in game_activity
          and "STATE_4096_GAME" in game_activity)
    check("4096 preferences now affect gameplay and records page text is accurate",
          '"4096".equals(gameId)' in game_settings
          and '"4096".equals(gameId)' in game_catalog
          and "Current score and local best score" in game_catalog)
    check("4096 JVM tests cover merge, no-op, undo, restore, win, game-over and difficulty",
          all(name in game_tests for name in (
              "fourEqualTilesMergeInPairsRatherThanCascadingIntoOneTile",
              "aNewlyMergedTileCannotMergeAgainInTheSameMove",
              "noOpDoesNotSpawnOrCreateAnUndoPoint",
              "undoRestoresBoardAndScoreExactlyOnce",
              "saveAndRestorePreserveBoardScoreAndUndo",
              "reaching4096PausesUntilThePlayerChoosesToContinue",
              "aFullBoardWithoutAdjacentEqualsIsGameOver",
              "difficultyChangesTheFrequencyOfHelpfulFourTiles")))
    check("4096 specification records local saves and integrated licensed audio",
          all(term in game_spec for term in (
              "mochi_4096_game", "Automatic saves", "Quiet Gears",
              "MochiAudioController", "owner to install and review", "Goal 07")))
    check("4096 event audio is routed by the matching gameplay result",
          all(term in game_screen for term in (
              "play4096Slide", "play4096Merge", "play4096Undo",
              "play4096Victory", "play4096NoMoves"))
          and "engine.lastMergedValue()" in game_screen)
except Exception as exc:
    check("Goal 06 4096 source and specification validate", False, str(exc))

# Shared Mochi companion and live typewriter: the same presentation system serves games and startup.
companion_required = [
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionBrain.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionSizing.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiTypewriter.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiTypingTiming.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiCompanionBrainTest.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiCompanionSizingTest.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiTypingTimingTest.java",
    "docs/architecture/MOCHI-COMPANION.md",
]
check("Shared Mochi companion, typewriter, sizing, tests and architecture spec exist",
      all((ROOT / rel).is_file() for rel in companion_required))
try:
    companion_brain = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionBrain.java").read_text()
    companion_sizing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionSizing.java").read_text()
    companion_view = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java").read_text()
    typewriter = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiTypewriter.java").read_text()
    typing_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiTypingTiming.java").read_text()
    companion_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiCompanionBrainTest.java").read_text()
    sizing_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiCompanionSizingTest.java").read_text()
    typing_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiTypingTimingTest.java").read_text()
    companion_spec = (ROOT / "docs/architecture/MOCHI-COMPANION.md").read_text()
    startup_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomeTiming.java").read_text()
    startup_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomeTimingTest.java").read_text()

    check("Mochi copy banks define all six game identities and their event categories",
          all(name in companion_brain for name in (
              "NUMBER_GARDEN", "MAZE", "TETRIS", "SNAKE", "SUDOKU", "MINESWEEPER"))
          and all(event in companion_brain for event in (
              "SPAWN_TWO", "SPAWN_FOUR", "MERGE_LARGE", "DEAD_END", "EXIT_REACHED",
               "ARROW_CLEARED", "ARROW_BLOCKED", "BOARD_OPENING",
              "FOUR_LINE_CLEAR", "LEVEL_UP", "FOOD_EATEN", "WALL_DANGER",
              "REGION_COMPLETE", "SOLVED", "SAFE_REVEAL", "FLAG_PLACED", "CLEARED")))
    check("Mochi selects locally authored lines without a model or network dependency",
          "chooseLine(" in companion_brain
          and "new Random()" in companion_brain
          and "linesFor(" in companion_brain)
    check("Mochi companion enters after one second and throttles ordinary speech",
          "ENTRY_DELAY_MS = 1000L" in companion_view
          and "MESSAGE_COOLDOWN_MS = 1900L" in companion_view
          and "isHighPriority(event)" in companion_view)
    check("Mochi avatar is one quarter of the board with bounded responsive sizing",
          "BOARD_RATIO_PERCENT = 25" in companion_sizing
          and "MIN_AVATAR_DP = 64" in companion_sizing
          and "MAX_AVATAR_DP = 120" in companion_sizing
          and "useSideRail(" in companion_sizing
          and "avatarSizeDp" in sizing_tests)
    check("Mochi speech types at 25ms per character and announces only the completed line",
          "CHARACTER_DELAY_MS = 25L" in typing_timing
          and "MochiTypingTiming.CHARACTER_DELAY_MS" in typewriter
          and "announceForAccessibility" in typewriter
          and "setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE)" in typewriter
          and "eachCharacterGetsAConsistentTwentyFiveMillisecondBeat" in typing_tests)
    check("Startup uses the shared typewriter before starting the full reading window",
          "typewriter.reveal(speech, phrase, shouldAnimateWelcome()" in game_activity
          and "MochiWelcomeTiming.GREETING_HOLD_MS" in game_activity
          and "MochiTypingTiming.durationForCharacterCount" in startup_timing
          and "typedGreetingAddsItsOwnTimeBeforeTheFullReadingWindow" in startup_tests)
    check("4096 transient event metadata is exposed without changing the v1 save schema",
          "public long lastSpawnedValue()" in game_engine
          and "public long lastMergedValue()" in game_engine
          and "public long highestTile()" in game_engine
          and "lastMoveExposesMergeAndSpawnSignalsForMochiWithoutChangingSaveData" in game_tests
          and "transientCompanionSignalsResetOnUndoAndRestore" in game_tests)
    check("Mochi companion tests cover all game pools and private-feature copy boundaries",
          "everyGameHasAnOpeningLineAndGameSpecificProgressCopy" in companion_tests
          and "everyPublishedCompanionLineAvoidsPrivateControlTopics" in companion_tests
          and "contextualValueCanBeInsertedAndAdjacentLinesDoNotRepeat" in companion_tests)
    check("Mochi companion specification records placements and four integrated game identities",
          all(term in companion_spec for term in (
              "Amaze-style Maze", "Tetris", "Snake", "Sudoku", "Minesweeper",
              "25% of the shorter side", "not an LLM",
              "4096, Maze, Tetris and Snake", "Sudoku and Minesweeper")))
except Exception as exc:
    check("Mochi companion and typewriter source validate", False, str(exc))

# Staged audio inventory must remain present, valid and deliberately disconnected from playback.
audio_root = ROOT / "assets/audio"
audio_zip = audio_root / "SFX-Library-CC0.zip"
audio_manifest = audio_root / "manifest.json"
audio_readme = audio_root / "README.md"
try:
    audio_data = json.loads(audio_manifest.read_text())
    with zipfile.ZipFile(audio_zip) as archive:
        audio_names = [n for n in archive.namelist() if n.lower().endswith(".wav")]
        bad_audio = []
        for name in audio_names:
            try:
                with archive.open(name) as stream:
                    header = stream.read(44)
                valid = (len(header) == 44 and header[:4] == b"RIFF"
                         and header[8:12] == b"WAVE" and header[12:16] == b"fmt "
                         and header[36:40] == b"data"
                         and int.from_bytes(header[22:24], "little") == 1
                         and int.from_bytes(header[24:28], "little") == 24000
                         and int.from_bytes(header[34:36], "little") == 16)
                if not valid:
                    bad_audio.append(name)
            except Exception:
                bad_audio.append(name)
        check("staged CC0 SFX archive and provenance documents exist",
              audio_zip.is_file() and audio_manifest.is_file() and audio_readme.is_file()
              and (audio_root / "LICENSE-CC0-1.0.md").is_file()
              and (audio_root / "SOURCES-AND-EXPANSIONS.md").is_file())
        check("staged sound library manifest matches its valid WAV inventory",
              len(audio_names) == audio_data.get("soundCount")
              and len(audio_data.get("sounds", [])) == len(audio_names)
              and not bad_audio,
              f"{len(audio_names)} WAV files; invalid: {bad_audio[:6]}")
        check("original SFX source archive is retained without being loaded directly by the app",
              audio_data.get("status") == "STAGING_ONLY_NOT_WIRED"
              and "source/staging archive" in audio_readme.read_text().lower()
              and "not loaded directly" in audio_readme.read_text().lower())
except Exception as exc:
    check("staged audio library validates", False, str(exc))


# Goal 07 — Amaze-style arrow-clearance Maze module.
maze_required = [
    "android/app/src/main/java/com/homehost/redmipad/MazeEngine.java",
    "android/app/src/main/java/com/homehost/redmipad/MazeStore.java",
    "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java",
    "android/app/src/test/java/com/homehost/redmipad/MazeEngineTest.java",
    "docs/architecture/GAME-MAZE.md",
]
check("Goal 07 Maze engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in maze_required))
try:
    maze_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeEngine.java").read_text()
    maze_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeStore.java").read_text()
    maze_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java").read_text()
    maze_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    maze_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MazeEngineTest.java").read_text()
    maze_spec = (ROOT / "docs/architecture/GAME-MAZE.md").read_text()
    check("Maze rules require a clear line to the grid edge and remove only legal arrows",
          "firstBlocker" in maze_engine and "clearArrow" in maze_engine
          and "rayHasNoArrows" in maze_engine)
    check("Maze generator verifies every generated board is solvable",
          "generateDirections" in maze_engine and "canComplete(best, allActive, size)" in maze_engine
          and "GENERATION_ATTEMPTS" in maze_engine)
    check("Maze saves are versioned, validated and isolated from 4096/host data",
          "MAZE1" in maze_engine and "mochi_maze_game" in maze_store
          and "SettingsStore.AUTO_SAVE" in maze_store)
    check("Maze is connected only to its typed arcade route and survives Activity recreation",
          "route.game() == ArcadeNavigator.GameId.MAZE" in maze_activity
          and "new MazeGameScreen" in maze_activity
          and "STATE_MAZE_GAME" in maze_activity)
    check("Maze board is touch-first with spoken actions for every currently clear arrow",
          "onTouchEvent" in maze_screen and "ACCESSIBILITY_ACTION_BASE" in maze_screen
          and "Clear arrow at row" in maze_screen
          and "performAccessibilityAction" in maze_screen)
    check("Maze settings difficulty and animation preferences affect the game",
          'gameKey("maze", "difficulty")' in maze_screen
          and 'gameKey("maze", "animations")' in maze_screen
          and '"Calm"' in (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text())
    check("Maze tests cover solvability, blockers, clears, progression and save validation",
          all(name in maze_tests for name in (
              "generatedBoardsAreSolvableAtEveryDifficulty",
              "blockedArrowReportsItsFirstBlockerAndCannotBeCleared",
              "clearingArrowIncreasesMovesAndNeverAllowsItToBeClearedTwice",
              "saveAndRestorePreserveTheExactPuzzleAndProgress",
              "restoreRejectsMalformedOrImpossibleStates",
              "restartRestoresTheOriginalLayoutAndNextPuzzleIncrementsLevel")))
    check("Maze uses the shared Mochi companion and integrated event-specific audio",
          "MochiCompanionBrain.Game.MAZE" in maze_screen
          and "MochiCompanionBrain.Event.ARROW_CLEARED" in maze_screen
          and "audio playback is integrated for goal 07" in maze_spec.lower()
          and "playMazeGoalReached" in maze_screen
          and "playMazeStep" in maze_screen
          and "playMazeBlocked" in maze_screen)
except Exception as exc:
    check("Goal 07 Maze source and specification validate", False, str(exc))

# Goal 08 — native Tetris module.
tetris_required = [
    "android/app/src/main/java/com/homehost/redmipad/TetrisEngine.java",
    "android/app/src/main/java/com/homehost/redmipad/TetrisStore.java",
    "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java",
    "android/app/src/test/java/com/homehost/redmipad/TetrisEngineTest.java",
    "docs/architecture/GAME-TETRIS.md",
]
check("Goal 08 Tetris engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in tetris_required))
try:
    tetris_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisEngine.java").read_text()
    tetris_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisStore.java").read_text()
    tetris_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java").read_text()
    tetris_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    tetris_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    tetris_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/TetrisEngineTest.java").read_text()
    tetris_spec = (ROOT / "docs/architecture/GAME-TETRIS.md").read_text()
    check("Tetris engine defines a 10x20 well, seven-bag pieces, gravity, hold and rotation",
          all(term in tetris_engine for term in (
              "WIDTH = 10", "HEIGHT = 20", "addShuffledBag", "rotateClockwise",
              "rotateCounterClockwise", "hardDrop", "softDrop", "boolean hold()",
              "gravityDelayMs", "clearFullRows")))
    check("Tetris versioned save includes board, active piece, held piece, preview queue and PRNG state",
          "TETRIS1" in tetris_engine and "randomState" in tetris_engine
          and "nextQueue" in tetris_engine and "public static TetrisEngine restore" in tetris_engine
          and "mochi_tetris_game" in tetris_store and "SettingsStore.AUTO_SAVE" in tetris_store
          and "best." in tetris_store)
    check("Tetris gameplay connects touch controls, ghost landing preview and accessible actions",
          "handleBoardTouch" in tetris_screen and "ghostY()" in tetris_screen
          and "Move piece left" in tetris_screen and "Rotate clockwise" in tetris_screen
          and "Hard drop" in tetris_screen and "Hold piece" in tetris_screen
          and "setMinHeight(dp(48))" in tetris_screen)
    check("Tetris responds to live animation preferences and Mochi companion events",
          "SettingsStore.reducedMotion(activity)" in tetris_screen
          and 'gameKey("tetris", "animations")' in tetris_screen
          and "MochiCompanionBrain.Game.TETRIS" in tetris_screen
          and "MochiCompanionBrain.Event.FOUR_LINE_CLEAR" in tetris_screen
          and "MochiCompanionBrain.Event.STACK_HIGH" in tetris_screen)
    check("Tetris uses existing difficulty choices and accurate local score settings",
          'gameKey("tetris", "difficulty")' in tetris_screen
          and '"Chill", "Standard", "Fast"' in tetris_catalog
          and "High score and cleared-line records are stored locally" in tetris_catalog
          and "Automatic saves preference" in tetris_catalog)
    check("Tetris is wired to its typed arcade route and Activity lifecycle",
          "route.game() == ArcadeNavigator.GameId.TETRIS" in tetris_activity
          and "new TetrisGameScreen" in tetris_activity and "STATE_TETRIS_GAME" in tetris_activity
          and "tetrisGameScreen.pauseForLifecycle()" in tetris_activity
          and "tetrisGameScreen.shutdown()" in tetris_activity
          and 'startGameMusic(this, "tetris")' in tetris_activity)
    check("Tetris event sounds are tied to actual landing, line-clear and level-up events",
          "playTetrisBlockLand" in tetris_screen and "playTetrisLineClear" in tetris_screen
          and "playTetrisLevelUp" in tetris_screen and "lastPieceLocked()" in tetris_screen
          and "lastClearedLines()" in tetris_screen and "lastLevelUp()" in tetris_screen)
    check("Tetris JVM tests cover seven-bag, movement, rotation, drops, hold, scoring, levels and saves",
          all(name in tetris_tests for name in (
              "sevenBagContainsEachTetrominoExactlyOnceBeforeRepeating",
              "horizontalAndVerticalMovementRespectBoardEdges",
              "rotationUsesSafeWallKicksAndNeverOverlapsLockedCells",
              "softDropMovesOneCellAndHardDropLocksAtGhostPosition",
              "holdCanBeUsedOnceUntilThePieceLocks",
              "oneTwoThreeAndFourLineClearsUseTraditionalScoring",
              "tenthClearedLineAdvancesLevelAndGravityAccelerates",
              "holdAndNextQueueRestoreExactly", "pauseStopsInputAndGravityUntilResumed",
              "invalidAndCollidingSavesAreRejected")))
    check("Tetris specification documents offline privacy, state, input and audio",
          all(term in tetris_spec for term in (
              "10 × 20", "seven-bag", "Automatic saves", "TalkBack",
              "Peak Performance", "CC0", "No account access", "loop")))
except Exception as exc:
    check("Goal 08 Tetris source and specification validate", False, str(exc))

# Shared press feedback must honour the live Reduced Motion preference.
try:
    arcade_components = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text()
    check("shared press motion respects the live Reduced Motion preference",
          "SettingsStore.reducedMotion(context)" in arcade_components
          and "target.setScaleX(1f)" in arcade_components
          and "target.setTranslationY(0f)" in arcade_components)
except Exception as exc:
    check("shared press motion source validates", False, str(exc))

# Restored/synthetic 4096 boards must not generate and discard a random starting board.
try:
    game_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java").read_text()
    game_engine_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java").read_text()
    check("4096 restore and board fixtures do not consume discarded random spawns",
          "private Game4096Engine(Random random, int fourTileChancePercent, boolean initializeNewGame)" in game_engine_source
          and "new Game4096Engine(random, fourTileChancePercent, false)" in game_engine_source
          and "restoreAndBoardFixturesDoNotConsumeRandomNumbersBeforePlay" in game_engine_tests)
except Exception as exc:
    check("4096 constructor efficiency source validates", False, str(exc))

# Runtime audio for the six implemented games: 33 curated PlinkFX CC0 OGG effects.
try:
    audio_controller = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiAudioController.java").read_text()
    runtime_manifest = json.loads((audio_root / "runtime-manifest.json").read_text())
    runtime_sfx_manifest = json.loads((audio_root / "runtime-sfx/manifest.json").read_text())
    audio_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiAudioControllerTest.java").read_text()
    raw_dir = ROOT / "android/app/src/main/res/raw"

    runtime_effects = runtime_sfx_manifest.get("effects", [])
    runtime_effect_names = [f"{effect.get('resourceName', '')}.ogg" for effect in runtime_effects]
    runtime_manifest_effect_names = [
        Path(item.get("file", "")).stem
        for item in runtime_manifest.get("sharedUi", [])
        if item.get("file") != "startup_mochi_puff.wav"
    ] + [
        Path(effect.get("file", "")).stem
        for game in runtime_manifest.get("games", [])
        for effect in game.get("effects", [])
    ]
    expected_music = [
        "music_4096_quiet_gears.ogg", "music_maze_moonwell_glade.ogg",
        "music_tetris_peak_performance.mp3", "music_snake_harmony_in_the_mists.mp3",
        "music_minesweeper_dark_woods.ogg", "music_sudoku_slow_stride.ogg",
    ]
    expected_raw = [
        *runtime_effect_names,
        "startup_mochi_puff.wav",
        *expected_music,
    ]
    missing_raw = [name for name in expected_raw if not (raw_dir / name).is_file()]
    invalid_wav = []
    for name in [name for name in expected_raw if name.endswith(".wav")]:
        data = (raw_dir / name).read_bytes()
        if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
            invalid_wav.append(name)
    invalid_ogg = []
    for name in [name for name in expected_raw if name.endswith(".ogg")]:
        with (raw_dir / name).open("rb") as stream:
            if stream.read(4) != b"OggS":
                invalid_ogg.append(name)
    invalid_mp3 = []
    for name in [name for name in expected_raw if name.endswith(".mp3")]:
        with (raw_dir / name).open("rb") as stream:
            prefix = stream.read(3)
            valid_frame = len(prefix) >= 2 and prefix[0] == 0xFF and (prefix[1] & 0xE0) == 0xE0
            if prefix != b"ID3" and not valid_frame:
                invalid_mp3.append(name)
    check("runtime SFX manifest contains 33 unique PlinkFX CC0 OGG resources",
          len(runtime_effects) == 33
          and len(set(runtime_effect_names)) == 33
          and all(effect.get("license") == "CC0-1.0"
                  and effect.get("sourcePath", "").startswith("sounds/plinkfx/")
                  and effect.get("path", "").endswith(".ogg")
                  for effect in runtime_effects))
    check("runtime manifest references exactly the 33 curated OGG effects",
          len(set(runtime_manifest_effect_names)) == 33
          and set(runtime_manifest_effect_names) == {Path(name).stem for name in runtime_effect_names})
    check("runtime audio resources include PlinkFX UI/game effects, Mochi startup and six soundtracks",
          not missing_raw and not invalid_wav and not invalid_ogg and not invalid_mp3,
          f"missing={missing_raw}; invalid WAV={invalid_wav}; invalid OGG={invalid_ogg}; invalid MP3={invalid_mp3}")
    runtime_games = {item.get("game"): item for item in runtime_manifest.get("games", [])}
    check("runtime manifest records all six integrated game modules and event audio",
          runtime_manifest.get("status") == "SIX_GAME_MODULES_INTEGRATED_AUDIO_CONNECTED"
          and set(runtime_games) == {"4096", "Maze", "Tetris", "Snake", "Sudoku", "Minesweeper"}
          and all(runtime_games[name].get("status") == "INTEGRATED_GAMEPLAY"
                  for name in ("4096", "Maze", "Tetris", "Snake", "Sudoku", "Minesweeper"))
          and not any("Sudoku" in item and "paid" in item
                      for item in runtime_manifest.get("notActivated", [])))
    check("audio controller bounds separate SoundPools and streams looped music asynchronously",
          "setMaxStreams(4)" in audio_controller and "setOnLoadCompleteListener" in audio_controller
          and "prepareAsync()" in audio_controller and "setLooping(true)" in audio_controller
          and "AudioFocusRequest.Builder" in audio_controller and "fadeMusicTo" in audio_controller)
    merge_profile = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MergeAudioProfile.java").read_text()
    merge_profile_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MergeAudioProfileTest.java").read_text()
    check("4096 merge voice rises for each doubling and saturates safely",
          all(term in merge_profile for term in (
              "BASE_RATE", "RATE_PER_DOUBLING", "BASE_INTENSITY",
              "INTENSITY_PER_DOUBLING", "MAX_RATE", "usesLargeSample"))
          and all(term in merge_profile_test for term in (
              "everyDoublingValueReceivesItsOwnRisingPitchAndIntensity",
              "highValuesSaturateWithinSoundPoolLimits",
              "invalidAndNonMergeValuesDoNotCreateProfiles")))
    check("audio applies global mute, category levels and per-game overrides",
          all(term in audio_controller for term in ("SettingsStore.MASTER_MUTE",
              "SettingsStore.UI_VOLUME", "SettingsStore.GAME_MUSIC", "SettingsStore.GAME_EFFECTS",
              'gameKey(gameId, "music_volume")', 'gameKey(gameId, "effects_volume")')))
    activity_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    store_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsStore.java").read_text()
    settings_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    game_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java").read_text()
    maze_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java").read_text()
    tetris_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java").read_text()
    check("music is routed only to implemented game routes and released with Activity lifecycle",
          'startGameMusic(this, "4096")' in activity_audio
          and 'startGameMusic(this, "maze")' in activity_audio
          and 'startGameMusic(this, "tetris")' in activity_audio
          and 'startGameMusic(this, "snake")' in activity_audio
          and 'startGameMusic(this, "sudoku")' in activity_audio
          and 'startGameMusic(this, "minesweeper")' in activity_audio
          and "pauseForLifecycle(this)" in activity_audio
          and "MochiAudioController.release(this)" in activity_audio
          and "playStartupPuff" in activity_audio)
    check("4096 and Maze gameplay cues use the game-effects bus without generic UI stacking",
          "performHapticOnly(boardFrame)" in game_audio and "play4096Merge" in game_audio
          and "play4096Victory" in game_audio and "play4096NoMoves" in game_audio
          and "play4096Undo" in game_audio
          and "performHapticOnly(boardView)" in maze_audio and "playMazeStep" in maze_audio
          and "playMazeGoalReached" in maze_audio and "playMazeBlocked" in maze_audio)
    check("Tetris cues are emitted only on piece lock, line clear and level-up events",
          all(term in tetris_audio for term in (
              "playTetrisBlockLand", "playTetrisLineClear", "playTetrisLevelUp",
              "lastPieceLocked()", "lastClearedLines()", "lastLevelUp()")))
    snake_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeEngine.java").read_text()
    snake_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java").read_text()
    snake_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/SnakeEngineTest.java").read_text()
    check("Snake rules cover queued turns, tail-vacating collision, speed progression and validated saves",
          all(term in snake_engine_source for term in (
              "WIDTH = 20", "HEIGHT = 22", "queueDirection", "collisionLimit",
              "lastSpeedUp", "serialize()", "restore(String encoded)", "nextRandomInt"))
          and all(term in snake_test_source for term in (
              "directionQueueRejectsImmediateReverse", "ordinaryMoveMayEnterTheTailCell",
              "selfCollisionEndsRun", "savedRandomStateContinuesTheSameFoodSequence",
              "malformedOrInconsistentSavesAreRejected")))
    check("Snake screen connects swipe, D-pad, keyboard, TalkBack, companion and real audio events",
          all(term in snake_screen_source for term in (
              "playSnakeFoodPickup", "playSnakeGrowth", "playSnakeWallBump",
              "MochiCompanionBrain.Game.SNAKE", "handleBoardTouch", "onKeyDown",
              "AccessibilityNodeInfo.AccessibilityAction", "pauseForRouteChange",
              "SnakeStore.saveProgress")))
    queued_audio_events = (
        "playSudokuCellSelect", "playSudokuInvalid", "playSudokuSolved",
        "playMinesweeperReveal", "playMinesweeperFlag", "playMinesweeperMineHit",
        "playMinesweeperBoardCleared",
    )
    check("Sudoku and Minesweeper game-event APIs are registered in the shared controller",
          all(term in audio_controller for term in queued_audio_events)
          and "float intensityMultiplier, float playbackRate" in audio_controller)
    sudoku_audio_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java").read_text()
    minesweeper_audio_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java").read_text()
    check("Sudoku and Minesweeper emit sound effects from actual gameplay events",
          all(term in sudoku_audio_screen for term in (
              "playSudokuInvalid", "playSudokuCellSelect", "playSudokuSolved"))
          and all(term in minesweeper_audio_screen for term in (
              "playMinesweeperFlag", "playMinesweeperMineHit",
              "playMinesweeperBoardCleared", "playMinesweeperReveal")))
    check("UI sound effects are separate from preference-gated haptics and settings apply live",
          "MochiAudioController.playUiTap" in store_audio and "performHapticOnly" in store_audio
          and "playUiToggle" in settings_audio and "playUiSelect" in settings_audio
          and "refreshVolumes" in settings_audio)
    check("audio volume composition tests cover mute, scaling and clamping",
          "effectiveVolumeCombinesGlobalAndPerGameLevels" in audio_test
          and "effectiveVolumeClampsOutOfRangePreferences" in audio_test
          and "effectivePercent" in audio_test)
    music_manifest = json.loads((audio_root / "music/manifest.json").read_text())
    music_tracks = {track.get("game"): track for track in music_manifest.get("tracks", [])}
    check("music manifest records six distinct integrated CC0 game tracks",
          music_manifest.get("status") == "SIX_GAME_TRACKS_INTEGRATED"
          and len(music_tracks) == 6
          and all(music_tracks[name].get("status") == "INTEGRATED_RUNTIME"
                  for name in ("4096", "maze", "tetris", "snake", "sudoku", "minesweeper"))
          and music_tracks["sudoku"].get("sourceUrl") == "https://opengameart.org/content/slow-stride"
          and music_tracks["sudoku"].get("licence") == "CC0 1.0")
except Exception as exc:
    check("runtime audio integration and resource manifest validate", False, str(exc))


# Goals 10–11 — completed native Sudoku and Minesweeper modules.
try:
    sudoku_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuEngine.java").read_text()
    sudoku_store_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuStore.java").read_text()
    sudoku_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java").read_text()
    sudoku_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/SudokuEngineTest.java").read_text()
    mine_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperEngine.java").read_text()
    mine_store_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperStore.java").read_text()
    mine_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java").read_text()
    mine_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MinesweeperEngineTest.java").read_text()
    arcade_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    game_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    colors_root = ET.parse(ROOT / "android/app/src/main/res/values/game_draft_colors.xml").getroot()
    color_names = {entry.get("name") for entry in colors_root.findall("color")}
    sudoku_color_refs = set(re.findall(r"R\.color\.(sudoku_[a-z0-9_]+)", sudoku_screen_source))
    mine_color_refs = set(re.findall(r"R\.color\.(mine_[a-z0-9_]+)", mine_screen_source))
    check("Sudoku engine generates unique seeded 9x9 puzzles and supports notes, hints and mistake detection",
          all(term in sudoku_engine_source for term in (
              "SIZE = 9", "countSolutions(puzzle, 2) == 1",
              "candidateMaskAt", "toggleNote", "revealHint",
              "mistakeCount", "SDK1", "restore(String encoded)")))
    check("Sudoku local store respects Auto Save and records difficulty best solve times",
          all(term in sudoku_store_source for term in (
              "SettingsStore.AUTO_SAVE", "best_seconds.",
              "loadElapsedSeconds", "recordSolved", "clearActiveGame")))
    check("Sudoku screen uses the shared companion, accessible board, timer and real game audio",
          all(term in sudoku_screen_source for term in (
              "MochiCompanionBrain.Game.SUDOKU", "MochiCompanionView.Placement.LOWER_DOCK",
              "ACTION_SELECT_CELL_BASE", "checkBoard", "toggleNote",
              "pauseForLifecycle", "shutdown", "playSudokuSolved")))
    check("Sudoku JVM tests cover uniqueness, fixed clues, candidate notes, mistakes, hints and saves",
          all(term in sudoku_test_source for term in (
              "generatedPuzzleHasAValidUniqueSolutionAndKeepsItsSeed",
              "fixedCluesCannotBeChangedAndDuplicateEntriesAreRejected",
              "notesUseOnlyCandidatesAndCanBeToggledOff",
              "nonConflictingWrongEntryIsAcceptedAndMarkedAsMistake",
              "hintFillsAnEmptyCellWithItsSolutionValue",
              "saveRestorePreservesCluesValuesNotesAndRejectsCorruption")))
    check("Minesweeper engine provides standard presets, safe first-click, flood fill, flags, chording and versioned saves",
          all(term in mine_engine_source for term in (
              "rowsForDifficulty", "minesForDifficulty", "initializeBoard",
              "Math.abs(row - safeRow) <= 1", "ArrayDeque<Integer>",
              "toggleFlag", "private int chord(", "RESULT_EXPLODED",
              "RESULT_WON", "MNS1", "restore(String encoded)")))
    check("Minesweeper local store respects Auto Save and records best clear times and wins",
          all(term in mine_store_source for term in (
              "SettingsStore.AUTO_SAVE", "best_seconds.", "wins.",
              "loadElapsedSeconds", "recordWin", "clearActiveGame")))
    check("Minesweeper screen integrates reveal/flag modes, pan, accessibility, timer and Mochi",
          all(term in mine_screen_source for term in (
              "MochiCompanionBrain.Game.MINESWEEPER",
              "MochiCompanionView.Placement.LOWER_DOCK",
              "Mode: Reveal", "Mode: Flag", "HorizontalScrollView",
              "updateBoardSizeIfNeeded", "ACTION_REVEAL_CELL_BASE",
              "pauseForLifecycle", "shutdown", "playMinesweeperBoardCleared")))
    check("Minesweeper board has explicit natural measurement and OEM-safe Canvas drawing",
          "setWillNotDraw(false)" in mine_screen_source
              and "setLayerType(View.LAYER_TYPE_SOFTWARE, null)" in mine_screen_source
              and "setMeasuredDimension(dp(engine.columns() * CELL_DP), dp(engine.rows() * CELL_DP))"
                  in mine_screen_source)
    check("Sudoku generation runs on a cancellable background worker instead of blocking the UI thread",
          all(term in sudoku_screen_source for term in (
              "Executors.newSingleThreadExecutor", "PUZZLE_GENERATOR.submit",
              "Process.THREAD_PRIORITY_BACKGROUND", "task.cancel(true)",
              "PENDING_STATE_VERSION", "generatingPuzzle"))
          and "throw new CancellationException" in sudoku_engine_source
          and "interruptedWorkerCancelsGenerationImmediately" in sudoku_test_source)

    check("Minesweeper JVM tests cover presets, safe opening, flags, flood, chording, loss, win and restore",
          all(term in mine_test_source for term in (
              "presetsMatchTheClassicBoardSizesAndMineCounts",
              "firstRevealAlwaysHasAnEmptySafeThreeByThreeOpening",
              "flagsCanBePlacedBeforeTheFirstRevealAndPersist",
              "floodFillRevealsAConnectedEmptyRegion",
              "correctChordRevealsUnflaggedNeighbours",
              "mineHitEndsTheRoundRevealsMinesAndCanBeRestored",
              "clearingEverySafeCellWinsAndCanRestart")))
    check("Sudoku and Minesweeper are registered, saved and lifecycle-managed in the arcade Activity",
          all(term in arcade_activity for term in (
              "new SudokuGameScreen", "new MinesweeperGameScreen",
              "STATE_SUDOKU_GAME", "STATE_MINESWEEPER_GAME",
              "pauseForLifecycle()", "saveState()", "shutdown()")))
    check("Sudoku and Minesweeper have live difficulty and local-record Settings descriptions",
          all(term in game_catalog for term in (
              "Beginner", "Fastest solve times are stored locally",
              "Fastest clear times and total wins are stored locally",
              "exact mine layout, flags")))
    check("new puzzle-game colour tokens parse and all screen colour references are defined",
          sudoku_color_refs.issubset(color_names)
          and mine_color_refs.issubset(color_names)
          and len(sudoku_color_refs) >= 8 and len(mine_color_refs) >= 6,
          "Missing: " + ", ".join(sorted((sudoku_color_refs | mine_color_refs) - color_names)))
    resource_manifest = json.loads((ROOT / "assets/games/resource-manifest.json").read_text())
    check("game resource manifest marks the full six-game library integrated",
          resource_manifest.get("status") == "SIX_NATIVE_GAME_MODULES_IMPLEMENTED_RUNTIME_AUDIO_CONNECTED"
          and all(entry.get("implementationStatus", "").endswith("NATIVE_MODULE_IMPLEMENTED")
                  for entry in resource_manifest.get("games", []))
          and all(entry.get("audioPlaybackStatus") == "INTEGRATED_RUNTIME"
                  for entry in resource_manifest.get("games", [])))
except Exception as exc:
    check("Goals 10–11 completed puzzle-game source and integration validate", False, str(exc))

# Device performance baseline — Galaxy M06 5G / original Redmi Pad.
try:
    game_screen_paths = {
        "4096": ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java",
        "maze": ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java",
        "tetris": ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java",
        "snake": ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java",
        "sudoku": ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java",
        "minesweeper": ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java",
    }
    game_screens = {name: path.read_text() for name, path in game_screen_paths.items()}
    manifest_root = ET.parse(ROOT / "android/app/src/main/AndroidManifest.xml").getroot()
    android_ns = "{http://schemas.android.com/apk/res/android}"
    application = manifest_root.find("application")
    check("game screens use hardware Canvas by default with a bounded Minesweeper compatibility fallback",
          all("setLayerType(View.LAYER_TYPE_SOFTWARE" not in source
              for name, source in game_screens.items() if name != "minesweeper")
          and "setLayerType(View.LAYER_TYPE_SOFTWARE, null)" in game_screens["minesweeper"]
          and application is not None
          and application.get(android_ns + "hardwareAccelerated") == "true")
    check("Tetris and Snake cell drawing avoids per-cell RectF allocations",
          "new RectF(" not in game_screens["tetris"]
          and "new RectF(" not in game_screens["snake"])
    check("Maze reuses one arrow-head Path across board draws",
          "private final Path arrowHeadPath = new Path();" in game_screens["maze"]
          and "arrowHeadPath.reset();" in game_screens["maze"]
          and game_screens["maze"].count("new Path()") == 1)
    check("application does not request a larger heap for the six-game layer",
          application is not None and application.get(android_ns + "largeHeap") != "true")
except Exception as exc:
    check("target-device game performance baseline validates", False, str(exc))

for name, ok, detail in checks:
    print(("PASS" if ok else "FAIL") + "  " + name + (f" — {detail}" if detail and not ok else ""))
print(f"\n{sum(ok for _, ok, _ in checks)}/{len(checks)} checks passed")
sys.exit(1 if failures else 0)
, home_content, re.MULTILINE)
    check("Mochi home has 40–60 curated comments with recent-line avoidance",
          40 <= len(home_comments) <= 60
          and len(set(home_comments)) == len(home_comments)
          and "RECENT_COUNT = 3" in home_content
          and "selectionAvoidsTheThreeMostRecentComments" in home_content_test)
    check("home invitation bell toggles one-game state with accessibility feedback",
          "MochiHomeContent.toggleNextGameInvitation(this)" in arcade_activity
          and "consumeNextGameInvitation(Context context)" in home_content
          and "Invite Mochi to the next game." in arcade_activity
          and "Mochi is invited to the next game. Tap to cancel." in arcade_activity)
    check("Mochi invitation bell vector resources parse",
          all((ROOT / rel).is_file()
              and ET.parse(ROOT / rel).getroot().tag.endswith("vector")
              for rel in (
                  "android/app/src/main/res/drawable/ic_mochi_invite_bell.xml",
                  "android/app/src/main/res/drawable/ic_mochi_invite_bell_active.xml")))
    check("Settings specification records persistence and explicit feature boundaries",
          all(term in settings_spec for term in (
              "eight ordinary categories", "mochi_hub_settings", "Goal 12",
              "audio channel", "search", "scroll position")))
except Exception as exc:
    check("Goal 05 Settings source and specification validate", False, str(exc))

# Goals 12–14: production Nerds Only gate and the two complete theme routes.
goal12_required = [
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/NerdsOnlyAccess.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PasscodeStore.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinVerifier.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinAttemptLimiter.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/ThemeChoiceDialog.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/WarpDriveDialog.java",
    "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/MochiEntryDialog.java",
    "workbench/nerds-only/device-status/src/main/java/com/homehost/nerdsonly/status/DeviceStatusRegistry.java",
    "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java",
    "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java",
    "workbench/nerds-only/jarvis-theme/src/main/AndroidManifest.xml",
    "workbench/nerds-only/cute-theme/src/main/AndroidManifest.xml",
]
check("Goals 12–14 access and theme source files exist",
      all((ROOT / rel).is_file() for rel in goal12_required))
try:
    settings_gradle = (ROOT / "android/settings.gradle.kts").read_text()
    app_gradle = (ROOT / "android/app/build.gradle.kts").read_text()
    settings_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    gate = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/NerdsOnlyAccess.java").read_text()
    pin = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/PinVerifier.java").read_text()
    jarvis = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/java/com/homehost/nerdsonly/jarvis/JarvisDashboardActivity.java").read_text()
    mochi = (ROOT / "workbench/nerds-only/cute-theme/src/main/java/com/homehost/nerdsonly/mochi/MochiDashboardActivity.java").read_text()
    mochi_entry = (ROOT / "workbench/nerds-only/feature/src/main/java/com/homehost/nerdsonly/MochiEntryDialog.java").read_text()
    feature_manifest = (ROOT / "workbench/nerds-only/feature/src/main/AndroidManifest.xml").read_text()
    jarvis_manifest = (ROOT / "workbench/nerds-only/jarvis-theme/src/main/AndroidManifest.xml").read_text()
    mochi_manifest = (ROOT / "workbench/nerds-only/cute-theme/src/main/AndroidManifest.xml").read_text()

    check("production Android includes all Nerds Only modules",
          all(f'"{module}"' in settings_gradle for module in (
              ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi", ":device-status"))
          and all(f'implementation(project("{module}"))' in app_gradle for module in (
              ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi", ":device-status")))
    check("real Settings row opens the passcode gate and selected dashboard",
          "NerdsOnlyAccess.bindToSettingsRow" in settings_activity
          and "JarvisDashboardActivity.class" in settings_activity
          and "MochiDashboardActivity.class" in settings_activity
          and "implemented in a later milestone" not in settings_activity)
    check("passcode verifier uses salted PBKDF2-HMAC-SHA256 with a constant-time compare",
          "PBKDF2WithHmacSHA256" in pin and "PBKDF2_ITERATIONS = 210_000" in pin
          and "MessageDigest.isEqual" in pin and "SALT_LENGTH_BYTES = 16" in pin)
    check("theme choice runs before a theme-specific entry transition",
          gate.index("ThemeChoiceDialog chooser") < gate.index("new WarpDriveDialog")
          and gate.index("new WarpDriveDialog") < gate.index("new MochiEntryDialog"))
    check("both theme Activities are non-exported",
          'android:exported="false"' in jarvis_manifest
          and 'android:exported="false"' in mochi_manifest)
    check("J.A.R.V.I.S. provides the same six workspaces",
          all(f"Page.{name}" in jarvis for name in ("CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS")))
    check("Mochi provides the same six workspaces in the same route order",
          all(f"Page.{name}" in mochi for name in ("CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS"))
          and "addNavItem(Page.CORE" in mochi
          and "addNavItem(Page.SYSTEMS" in mochi)
    check("Mochi Notes are folder-granted, read-only and on-demand",
          "ACTION_OPEN_DOCUMENT_TREE" in mochi
          and "NotesAccessRegistry.addFolderGrant" in mochi
          and "NotesAccessRegistry.readNote" in mochi
          and "setTextIsSelectable(true)" in mochi
          and "no create, edit or delete path" in mochi.lower())
    check("Mochi diagnostics explicitly distinguish unavailable features",
          "buildSystems" in mochi
          and "Full messaging" in mochi
          and "Screen sharing" in mochi
          and "Remote input" in mochi
          and "Not implemented" in mochi)
    check("Mochi has an independent reduced-motion sparkle entrance",
          "new MochiEntryDialog" in gate and "reducedMotion ? 140L" in mochi_entry
          and "drawSparkle" in mochi_entry)
    check("both dashboards mark stale device reports as not live",
          "snapshot.getDevices().isCurrent()" in jarvis
          and "snapshot.getDevices().isCurrent()" in mochi)
    check("Nerds Only module manifests do not export dashboard Activities",
          'android:exported="false"' in jarvis_manifest
          and 'android:exported="false"' in mochi_manifest)
    check("preview app is not included in production app module graph",
          ":preview" not in settings_gradle and "project(\"preview\")" not in app_gradle)
except Exception as exc:
    check("Goals 12–14 production integration and parity validate", False, str(exc))

# XML and JSON validity.
try:
    manifest = ET.parse(ROOT / "android/app/src/main/AndroidManifest.xml").getroot()
    check("Android manifest XML parses", True)
except Exception as exc:
    manifest = None
    check("Android manifest XML parses", False, str(exc))
for rel in ["database.rules.json", "firebase.json"]:
    try:
        json.loads((ROOT / rel).read_text())
        check(f"{rel} parses", True)
    except Exception as exc:
        check(f"{rel} parses", False, str(exc))

# Manifest declarations are important for Android 14 behavior.
if manifest is not None:
    ns = "{http://schemas.android.com/apk/res/android}"
    permissions = {e.get(ns + "name") for e in manifest.findall("uses-permission")}
    check("camera and microphone permissions declared", {"android.permission.CAMERA", "android.permission.RECORD_AUDIO"}.issubset(permissions))
    check("MANAGE_EXTERNAL_STORAGE declared", "android.permission.MANAGE_EXTERNAL_STORAGE" in permissions)
    app = manifest.find("application")
    services = {e.get(ns + "name"): e for e in app.findall("service")}
    notification = services.get(".NotificationHistoryService")
    check("Notification Listener is exported with system binding permission",
          notification is not None
          and notification.get(ns + "exported") == "true"
          and notification.get(ns + "permission") == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE")
    host = services.get(".HostService")
    check("HostService declares dataSync/camera/microphone FGS types",
          host is not None and host.get(ns + "foregroundServiceType") == "dataSync|camera|microphone")
    activities = {e.get(ns + "name"): e for e in app.findall("activity")}
    launcher = activities.get(".ArcadeActivity")
    legacy_console = activities.get(".MainActivity")
    launcher_filter = launcher.find("intent-filter") if launcher is not None else None
    launcher_actions = {node.get(ns + "name") for node in launcher_filter.findall("action")} if launcher_filter is not None else set()
    launcher_categories = {node.get(ns + "name") for node in launcher_filter.findall("category")} if launcher_filter is not None else set()
    check("Mochi Hub arcade is the exported launcher Activity",
          launcher is not None and launcher.get(ns + "exported") == "true"
          and "android.intent.action.MAIN" in launcher_actions
          and "android.intent.category.LAUNCHER" in launcher_categories)
    check("legacy host console remains non-exported",
          legacy_console is not None and legacy_console.get(ns + "exported") == "false"
          and legacy_console.find("intent-filter") is None)
    check("application launcher uses Mochi Hub adaptive icons",
          app.get(ns + "icon") == "@mipmap/ic_launcher"
          and app.get(ns + "roundIcon") == "@mipmap/ic_launcher_round"
          and app.get(ns + "label") == "Mochi Hub")
    settings_activity = activities.get(".SettingsActivity")
    check("ordinary Settings Activity is internal and non-exported",
          settings_activity is not None
          and settings_activity.get(ns + "exported") == "false"
          and settings_activity.find("intent-filter") is None)

# HTML-to-JS selector consistency.
html = (ROOT / "web/index.html").read_text()
js = (ROOT / "web/app.js").read_text()
html_ids = set(re.findall(r'\bid="([^"]+)"', html))
js_ids = set(re.findall(r'\$\("([A-Za-z0-9_-]+)"\)', js))
check("all JavaScript ID selectors exist in dashboard HTML", js_ids.issubset(html_ids),
      "Missing: " + ", ".join(sorted(js_ids - html_ids)))

# Quota guard must be a literal, and errors must fail closed.
turn = (ROOT / "android/app/src/main/java/com/homehost/redmipad/CloudflareTurnManager.java").read_text()
webrtc = (ROOT / "android/app/src/main/java/com/homehost/redmipad/WebRtcHost.java").read_text()
check("250 GB decimal monthly cutoff present", "250_000_000_000L" in turn)
check("TURN analytics query uses egressBytes", "egressBytes" in turn and "callsTurnUsageAdaptiveGroups" in turn)
check("TURN usage errors fail closed", "Refusing to assume zero usage" in turn and "blockTurn(" in webrtc)
check("app uses temporary Cloudflare credentials", "generate-ice-servers" in turn and "CREDENTIAL_TTL_SECONDS" in turn)
check("notification history is encrypted and bounded", "SecretStore.encrypt" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text()
      and "MAX_ROWS = 3000" in (ROOT / "android/app/src/main/java/com/homehost/redmipad/NotificationHistoryStore.java").read_text())

# Expected placeholders must remain visible until the owner adds their own project config.
config = (ROOT / "config/firebase-web.template.js").read_text()
check("Firebase browser config is a placeholder template", "REPLACE_WITH_FIREBASE_WEB_API_KEY" in config)

# YAML parse. PyYAML is optional; if absent the GitHub Actions runner will parse the real files.
try:
    import yaml
    for rel in [".github/workflows/homehost-build.yml", ".github/workflows/homehost-pages.yml"]:
        try:
            yaml.safe_load((ROOT / rel).read_text())
            check(f"{rel} YAML parses", True)
        except Exception as exc:
            check(f"{rel} YAML parses", False, str(exc))
except ImportError:
    check("PyYAML available for workflow parse", False, "Install PyYAML to run the optional YAML check.")

# Mochi's randomized cold-start welcome: phrase safety, no-repeat selection and animation assets.
welcome_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomePhrases.java").read_text()
welcome_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
welcome_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomePhrasesTest.java").read_text()
welcome_phrases = re.findall(r'^\s*"([^"\n]*)",?$', welcome_source, re.MULTILINE)
private_area_terms = re.compile(
    r'\b(messages?|chats?|calls?|camera|microphones?|devices?|files?|storage|'
    r'notifications?|pair(?:ing)?|connect(?:ion|ed)?|remote|host|network|'
    r'nerds?|monitor(?:ing)?|transfers?|accounts?|passwords?|security|recordings?)\b',
    re.IGNORECASE)
check("Mochi greeting bank contains 200–300 unique phrases",
      200 <= len(welcome_phrases) <= 300 and len(set(welcome_phrases)) == len(welcome_phrases))
check("Mochi greeting copy excludes private/control feature terms",
      all(not private_area_terms.search(phrase) for phrase in welcome_phrases))
check("Mochi greeting selection prevents consecutive repeats",
      "chooseIndex(previous, PHRASES.length" in welcome_source
      and "selected++" in welcome_source
      and "nextLaunchNeverRepeatsTheImmediatelyPreviousPhrase" in welcome_test)
check("Mochi welcome is cold-start-only and respects reduced motion",
      "showStartupWelcome();" in welcome_activity
      and "SettingsStore.reducedMotion(this)" in welcome_activity
      and "shouldAnimateWelcome()" in welcome_activity)
welcome_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomeTiming.java").read_text()
welcome_timing_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomeTimingTest.java").read_text()
welcome_prep_path = ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeStartupPreparation.java"
welcome_prep = welcome_prep_path.read_text() if welcome_prep_path.is_file() else ""
check("Mochi startup uses the staged 10.3-second schedule",
      "PREPARATION_MS = 3200L" in welcome_timing
      and "GREETING_HOLD_MS = 4800L" in welcome_timing
      and "LOOK_PAUSE_MS = 800L" in welcome_timing
      and "WINK_HOLD_MS = 900L" in welcome_timing
      and "EXIT_FADE_MS = 600L" in welcome_timing
      and "MINIMUM_TOTAL_MS = 10_300L" in welcome_timing)
check("Mochi stays open-eyed through the greeting and winks only after the look pause",
      welcome_activity.find("mascot.setImageResource(R.drawable.ic_mochi_mascot)")
          < welcome_activity.find("mascot.setImageResource(R.drawable.ic_mochi_wink)")
      and "beginMochiLookPause(" in welcome_activity
      and "startMochiWink(overlay, mascotDisc, mascot)" in welcome_activity
      and "MochiWelcomeTiming.GREETING_HOLD_MS" in welcome_activity
      and "MochiWelcomeTiming.LOOK_PAUSE_MS" in welcome_activity
      and "MochiWelcomeTiming.WINK_HOLD_MS" in welcome_activity)
check("Mochi startup timing tests verify every beat and the 10-second total",
      "openEyedPreparationFinishesBeforeTheGreetingAppears" in welcome_timing_test
      and "greetingGetsAFullReadingWindowBeforeTheLookPause" in welcome_timing_test
      and "winkIsTheLastCharacterBeatBeforeTheHomeTransition" in welcome_timing_test
      and "bothMotionModesKeepTheTenSecondSequenceDuration" in welcome_timing_test
      and "PREPARATION_MS + GREETING_HOLD_MS + LOOK_PAUSE_MS" in welcome_timing
      and "return fadeStartMs() + EXIT_FADE_MS;" in welcome_timing
      and "MochiWelcomeTiming.EXIT_FADE_MS" in welcome_activity)
check("Mochi startup remains cold-start-only and honors Reduced Motion",
      "showStartupWelcome();" in welcome_activity
      and "SettingsStore.reducedMotion(this)" in welcome_activity
      and "shouldAnimateWelcome()" in welcome_activity
      and "savedInstanceState == null" in welcome_activity)
check("Mochi greeting is announced only when revealed and hides the home until exit",
      "speech.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)" in welcome_activity
      and "composition.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO)" in welcome_activity
      and "View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS" in welcome_activity)
check("startup warm-up is local-only, asynchronous and never starts protected services",
      welcome_prep_path.is_file()
      and "ArcadeStartupPreparation.start(getApplicationContext())" in welcome_activity
      and 'new Thread(' in welcome_prep
      and "SettingsStore.getTextSize(context)" in welcome_prep
      and 'SettingsCatalog.gamePreferences("4096")' in welcome_prep
      and "Game4096Store.bestScore(context)" in welcome_prep
      and "MochiWelcomePhrases.phraseCount()" in welcome_prep
      and "FirebaseRuntime.getApp" not in welcome_prep
      and "HostService" not in welcome_prep
      and "CAMERA" not in welcome_prep
      and "RECORD_AUDIO" not in welcome_prep
      and "MANAGE_EXTERNAL_STORAGE" not in welcome_prep)

check("Mochi welcome wink and speech-tail vector assets parse",
      all((ROOT / rel).is_file() and ET.parse(ROOT / rel).getroot().tag.endswith("vector")
          for rel in (
              "android/app/src/main/res/drawable/ic_mochi_wink.xml",
              "android/app/src/main/res/drawable/ic_mochi_speech_tail.xml")))
check("Mochi welcome phrase safety tests are present",
      "greetingCopyDoesNotMentionPrivateAppCapabilities" in welcome_test
      and "phraseBankContainsBetweenTwoHundredAndThreeHundredUniqueLines" in welcome_test)

# Premium arcade game marks: every game uses a valid layered vector drawable.
game_art_paths = [
    "android/app/src/main/res/drawable/ic_game_4096.xml",
    "android/app/src/main/res/drawable/ic_game_maze.xml",
    "android/app/src/main/res/drawable/ic_game_tetris.xml",
    "android/app/src/main/res/drawable/ic_game_snake.xml",
    "android/app/src/main/res/drawable/ic_game_sudoku.xml",
    "android/app/src/main/res/drawable/ic_game_minesweeper.xml",
]
game_art_valid = True
game_art_details = []
for rel in game_art_paths:
    try:
        root = ET.parse(ROOT / rel).getroot()
        valid = root.tag == "vector" and len(root.findall("path")) >= 6
        game_art_valid = game_art_valid and valid
        game_art_details.append(f"{rel}: {len(root.findall('path'))} layers")
    except (ET.ParseError, OSError) as exc:
        game_art_valid = False
        game_art_details.append(f"{rel}: {exc}")
check("six premium arcade game marks are valid layered vector assets",
      game_art_valid, "; ".join(game_art_details))

# Goal 06 — isolated, playable 4096 game module.
goal06_required = [
    "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java",
    "android/app/src/main/java/com/homehost/redmipad/Game4096Store.java",
    "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java",
    "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java",
    "docs/architecture/GAME-4096.md",
]
check("Goal 06 game engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in goal06_required))
try:
    game_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java").read_text()
    game_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Store.java").read_text()
    game_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java").read_text()
    game_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    game_settings = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    game_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    game_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java").read_text()
    game_spec = (ROOT / "docs/architecture/GAME-4096.md").read_text()
    check("4096 engine defines a 4x4 board and a 4096 target",
          "SIZE = 4" in game_engine and "TARGET = 4096L" in game_engine)
    check("4096 merges each destination tile at most once and ignores no-op moves",
          "alreadyMerged" in game_engine and "boardsEqual(before.board, board)" in game_engine
          and "if (boardsEqual(before.board, board)) return false;" in game_engine)
    check("4096 spawns only after a changed move and supports four difficulty rates",
          "spawnTile();" in game_engine
          and "fourTileChanceForDifficulty" in game_engine
          and "return 20;" in game_engine and "return 10;" in game_engine and "return 5;" in game_engine)
    check("4096 has target pause/continue, game-over and one-step undo states",
          "continueAfterWin" in game_engine and "updateGameOver" in game_engine
          and "undoSnapshot" in game_engine and "public boolean undo()" in game_engine)
    check("4096 has a versioned, validated local save representation",
          "4096v1" in game_engine and "parseBoard" in game_engine
          and "powers of two" in game_engine.lower())
    check("4096 active board has a dedicated store and respects global automatic saves",
          '"mochi_4096_game"' in game_store
          and "SettingsStore.AUTO_SAVE" in game_store
          and "KEY_BEST_SCORE" in game_store
          and "loadSavedGame" in game_store)
    check("4096 is touch-swipe controlled with no visible pad or keyboard movement",
          "handleSwipe" in game_screen
          and "Math.min(pageWidthDp, 520)" in game_screen
          and "buildMovementPanel" not in game_screen
          and "GridLayout" not in game_screen
          and "KeyEvent" not in game_screen
          and "ACCESSIBILITY_MOVE_LEFT" in game_screen
          and "Swipe in any direction" in game_screen)
    check("4096 integrates the shared floating Mochi companion rather than a static card",
          "new MochiCompanionView" in game_screen
          and "MochiCompanionView.Placement.LOWER_DOCK" in game_screen
          and "MochiCompanionBrain.Game.NUMBER_GARDEN" in game_screen
          and "showCompanionReaction" in game_screen
          and "MOCHI'S NUMBER GARDEN" in game_screen
          and "buildCompanionCard" not in game_screen)
    check("4096 board accessibility retains directional actions without visible arrow controls",
          "configureBoardAccessibility" in game_screen
          and "buildBoardAccessibilityDescription" in game_screen
          and "Move tiles up" in game_screen
          and "Move tiles right" in game_screen)
    arcade_components = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text()
    check("Arcade tiles and icon actions install the shared tactile press motion",
          "installPressMotion(tile, context)" in arcade_components
          and "installPressMotion(action, context)" in arcade_components
          and "PathInterpolator(0.2f, 0f, 0f, 1f)" in arcade_components)
    check("Route transitions use a fluid enter/exit transform and respect Reduced Motion",
          "PathInterpolator(0.2f, 0f, 0f, 1f)" in game_activity
          and "setTranslationY(dp(10))" in game_activity
          and "SettingsStore.reducedMotion(this)" in game_activity)
    check("4096 UI uses the semantic tile-value ladder and score ribbon",
          all(("game4096_cell_" + suffix) in game_screen for suffix in (
              "empty", "2", "4", "8", "16", "32", "64", "128",
              "256", "512", "1024", "2048", "4096"))
          and "PERSONAL BEST" in game_screen
          and "buildBoardHeading" in game_screen)
    check("4096 screen respects reduced motion and haptic preferences",
          "SettingsStore.reducedMotion(activity)" in game_screen
          and "SettingsStore.performTapHaptic" in game_screen
          and 'gameKey("4096", "animations")' in game_screen)
    check("4096 is wired only to its existing typed arcade game route",
          "route.game() == ArcadeNavigator.GameId.GAME_4096" in game_activity
          and "new Game4096Screen" in game_activity
          and "STATE_4096_GAME" in game_activity)
    check("4096 preferences now affect gameplay and records page text is accurate",
          '"4096".equals(gameId)' in game_settings
          and '"4096".equals(gameId)' in game_catalog
          and "Current score and local best score" in game_catalog)
    check("4096 JVM tests cover merge, no-op, undo, restore, win, game-over and difficulty",
          all(name in game_tests for name in (
              "fourEqualTilesMergeInPairsRatherThanCascadingIntoOneTile",
              "aNewlyMergedTileCannotMergeAgainInTheSameMove",
              "noOpDoesNotSpawnOrCreateAnUndoPoint",
              "undoRestoresBoardAndScoreExactlyOnce",
              "saveAndRestorePreserveBoardScoreAndUndo",
              "reaching4096PausesUntilThePlayerChoosesToContinue",
              "aFullBoardWithoutAdjacentEqualsIsGameOver",
              "difficultyChangesTheFrequencyOfHelpfulFourTiles")))
    check("4096 specification records local saves and integrated licensed audio",
          all(term in game_spec for term in (
              "mochi_4096_game", "Automatic saves", "Quiet Gears",
              "MochiAudioController", "owner to install and review", "Goal 07")))
    check("4096 event audio is routed by the matching gameplay result",
          all(term in game_screen for term in (
              "play4096Slide", "play4096Merge", "play4096Undo",
              "play4096Victory", "play4096NoMoves"))
          and "engine.lastMergedValue()" in game_screen)
except Exception as exc:
    check("Goal 06 4096 source and specification validate", False, str(exc))

# Shared Mochi companion and live typewriter: the same presentation system serves games and startup.
companion_required = [
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionBrain.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionSizing.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiTypewriter.java",
    "android/app/src/main/java/com/homehost/redmipad/MochiTypingTiming.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiCompanionBrainTest.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiCompanionSizingTest.java",
    "android/app/src/test/java/com/homehost/redmipad/MochiTypingTimingTest.java",
    "docs/architecture/MOCHI-COMPANION.md",
]
check("Shared Mochi companion, typewriter, sizing, tests and architecture spec exist",
      all((ROOT / rel).is_file() for rel in companion_required))
try:
    companion_brain = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionBrain.java").read_text()
    companion_sizing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionSizing.java").read_text()
    companion_view = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java").read_text()
    typewriter = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiTypewriter.java").read_text()
    typing_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiTypingTiming.java").read_text()
    companion_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiCompanionBrainTest.java").read_text()
    sizing_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiCompanionSizingTest.java").read_text()
    typing_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiTypingTimingTest.java").read_text()
    companion_spec = (ROOT / "docs/architecture/MOCHI-COMPANION.md").read_text()
    startup_timing = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiWelcomeTiming.java").read_text()
    startup_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiWelcomeTimingTest.java").read_text()

    check("Mochi copy banks define all six game identities and their event categories",
          all(name in companion_brain for name in (
              "NUMBER_GARDEN", "MAZE", "TETRIS", "SNAKE", "SUDOKU", "MINESWEEPER"))
          and all(event in companion_brain for event in (
              "SPAWN_TWO", "SPAWN_FOUR", "MERGE_LARGE", "DEAD_END", "EXIT_REACHED",
               "ARROW_CLEARED", "ARROW_BLOCKED", "BOARD_OPENING",
              "FOUR_LINE_CLEAR", "LEVEL_UP", "FOOD_EATEN", "WALL_DANGER",
              "REGION_COMPLETE", "SOLVED", "SAFE_REVEAL", "FLAG_PLACED", "CLEARED")))
    check("Mochi selects locally authored lines without a model or network dependency",
          "chooseLine(" in companion_brain
          and "new Random()" in companion_brain
          and "linesFor(" in companion_brain)
    check("Mochi companion enters after one second and throttles ordinary speech",
          "ENTRY_DELAY_MS = 1000L" in companion_view
          and "MESSAGE_COOLDOWN_MS = 1900L" in companion_view
          and "isHighPriority(event)" in companion_view)
    check("Mochi avatar is one quarter of the board with bounded responsive sizing",
          "BOARD_RATIO_PERCENT = 25" in companion_sizing
          and "MIN_AVATAR_DP = 64" in companion_sizing
          and "MAX_AVATAR_DP = 120" in companion_sizing
          and "useSideRail(" in companion_sizing
          and "avatarSizeDp" in sizing_tests)
    check("Mochi speech types at 25ms per character and announces only the completed line",
          "CHARACTER_DELAY_MS = 25L" in typing_timing
          and "MochiTypingTiming.CHARACTER_DELAY_MS" in typewriter
          and "announceForAccessibility" in typewriter
          and "setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE)" in typewriter
          and "eachCharacterGetsAConsistentTwentyFiveMillisecondBeat" in typing_tests)
    check("Startup uses the shared typewriter before starting the full reading window",
          "typewriter.reveal(speech, phrase, shouldAnimateWelcome()" in game_activity
          and "MochiWelcomeTiming.GREETING_HOLD_MS" in game_activity
          and "MochiTypingTiming.durationForCharacterCount" in startup_timing
          and "typedGreetingAddsItsOwnTimeBeforeTheFullReadingWindow" in startup_tests)
    check("4096 transient event metadata is exposed without changing the v1 save schema",
          "public long lastSpawnedValue()" in game_engine
          and "public long lastMergedValue()" in game_engine
          and "public long highestTile()" in game_engine
          and "lastMoveExposesMergeAndSpawnSignalsForMochiWithoutChangingSaveData" in game_tests
          and "transientCompanionSignalsResetOnUndoAndRestore" in game_tests)
    check("Mochi companion tests cover all game pools and private-feature copy boundaries",
          "everyGameHasAnOpeningLineAndGameSpecificProgressCopy" in companion_tests
          and "everyPublishedCompanionLineAvoidsPrivateControlTopics" in companion_tests
          and "contextualValueCanBeInsertedAndAdjacentLinesDoNotRepeat" in companion_tests)
    check("Mochi companion specification records placements and four integrated game identities",
          all(term in companion_spec for term in (
              "Amaze-style Maze", "Tetris", "Snake", "Sudoku", "Minesweeper",
              "25% of the shorter side", "not an LLM",
              "4096, Maze, Tetris and Snake", "Sudoku and Minesweeper")))
except Exception as exc:
    check("Mochi companion and typewriter source validate", False, str(exc))

# Staged audio inventory must remain present, valid and deliberately disconnected from playback.
audio_root = ROOT / "assets/audio"
audio_zip = audio_root / "SFX-Library-CC0.zip"
audio_manifest = audio_root / "manifest.json"
audio_readme = audio_root / "README.md"
try:
    audio_data = json.loads(audio_manifest.read_text())
    with zipfile.ZipFile(audio_zip) as archive:
        audio_names = [n for n in archive.namelist() if n.lower().endswith(".wav")]
        bad_audio = []
        for name in audio_names:
            try:
                with archive.open(name) as stream:
                    header = stream.read(44)
                valid = (len(header) == 44 and header[:4] == b"RIFF"
                         and header[8:12] == b"WAVE" and header[12:16] == b"fmt "
                         and header[36:40] == b"data"
                         and int.from_bytes(header[22:24], "little") == 1
                         and int.from_bytes(header[24:28], "little") == 24000
                         and int.from_bytes(header[34:36], "little") == 16)
                if not valid:
                    bad_audio.append(name)
            except Exception:
                bad_audio.append(name)
        check("staged CC0 SFX archive and provenance documents exist",
              audio_zip.is_file() and audio_manifest.is_file() and audio_readme.is_file()
              and (audio_root / "LICENSE-CC0-1.0.md").is_file()
              and (audio_root / "SOURCES-AND-EXPANSIONS.md").is_file())
        check("staged sound library manifest matches its valid WAV inventory",
              len(audio_names) == audio_data.get("soundCount")
              and len(audio_data.get("sounds", [])) == len(audio_names)
              and not bad_audio,
              f"{len(audio_names)} WAV files; invalid: {bad_audio[:6]}")
        check("original SFX source archive is retained without being loaded directly by the app",
              audio_data.get("status") == "STAGING_ONLY_NOT_WIRED"
              and "source/staging archive" in audio_readme.read_text().lower()
              and "not loaded directly" in audio_readme.read_text().lower())
except Exception as exc:
    check("staged audio library validates", False, str(exc))


# Goal 07 — Amaze-style arrow-clearance Maze module.
maze_required = [
    "android/app/src/main/java/com/homehost/redmipad/MazeEngine.java",
    "android/app/src/main/java/com/homehost/redmipad/MazeStore.java",
    "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java",
    "android/app/src/test/java/com/homehost/redmipad/MazeEngineTest.java",
    "docs/architecture/GAME-MAZE.md",
]
check("Goal 07 Maze engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in maze_required))
try:
    maze_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeEngine.java").read_text()
    maze_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeStore.java").read_text()
    maze_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java").read_text()
    maze_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    maze_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MazeEngineTest.java").read_text()
    maze_spec = (ROOT / "docs/architecture/GAME-MAZE.md").read_text()
    check("Maze rules require a clear line to the grid edge and remove only legal arrows",
          "firstBlocker" in maze_engine and "clearArrow" in maze_engine
          and "rayHasNoArrows" in maze_engine)
    check("Maze generator verifies every generated board is solvable",
          "generateDirections" in maze_engine and "canComplete(best, allActive, size)" in maze_engine
          and "GENERATION_ATTEMPTS" in maze_engine)
    check("Maze saves are versioned, validated and isolated from 4096/host data",
          "MAZE1" in maze_engine and "mochi_maze_game" in maze_store
          and "SettingsStore.AUTO_SAVE" in maze_store)
    check("Maze is connected only to its typed arcade route and survives Activity recreation",
          "route.game() == ArcadeNavigator.GameId.MAZE" in maze_activity
          and "new MazeGameScreen" in maze_activity
          and "STATE_MAZE_GAME" in maze_activity)
    check("Maze board is touch-first with spoken actions for every currently clear arrow",
          "onTouchEvent" in maze_screen and "ACCESSIBILITY_ACTION_BASE" in maze_screen
          and "Clear arrow at row" in maze_screen
          and "performAccessibilityAction" in maze_screen)
    check("Maze settings difficulty and animation preferences affect the game",
          'gameKey("maze", "difficulty")' in maze_screen
          and 'gameKey("maze", "animations")' in maze_screen
          and '"Calm"' in (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text())
    check("Maze tests cover solvability, blockers, clears, progression and save validation",
          all(name in maze_tests for name in (
              "generatedBoardsAreSolvableAtEveryDifficulty",
              "blockedArrowReportsItsFirstBlockerAndCannotBeCleared",
              "clearingArrowIncreasesMovesAndNeverAllowsItToBeClearedTwice",
              "saveAndRestorePreserveTheExactPuzzleAndProgress",
              "restoreRejectsMalformedOrImpossibleStates",
              "restartRestoresTheOriginalLayoutAndNextPuzzleIncrementsLevel")))
    check("Maze uses the shared Mochi companion and integrated event-specific audio",
          "MochiCompanionBrain.Game.MAZE" in maze_screen
          and "MochiCompanionBrain.Event.ARROW_CLEARED" in maze_screen
          and "audio playback is integrated for goal 07" in maze_spec.lower()
          and "playMazeGoalReached" in maze_screen
          and "playMazeStep" in maze_screen
          and "playMazeBlocked" in maze_screen)
except Exception as exc:
    check("Goal 07 Maze source and specification validate", False, str(exc))

# Goal 08 — native Tetris module.
tetris_required = [
    "android/app/src/main/java/com/homehost/redmipad/TetrisEngine.java",
    "android/app/src/main/java/com/homehost/redmipad/TetrisStore.java",
    "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java",
    "android/app/src/test/java/com/homehost/redmipad/TetrisEngineTest.java",
    "docs/architecture/GAME-TETRIS.md",
]
check("Goal 08 Tetris engine, screen, local store, tests and specification exist",
      all((ROOT / rel).is_file() for rel in tetris_required))
try:
    tetris_engine = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisEngine.java").read_text()
    tetris_store = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisStore.java").read_text()
    tetris_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java").read_text()
    tetris_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    tetris_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    tetris_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/TetrisEngineTest.java").read_text()
    tetris_spec = (ROOT / "docs/architecture/GAME-TETRIS.md").read_text()
    check("Tetris engine defines a 10x20 well, seven-bag pieces, gravity, hold and rotation",
          all(term in tetris_engine for term in (
              "WIDTH = 10", "HEIGHT = 20", "addShuffledBag", "rotateClockwise",
              "rotateCounterClockwise", "hardDrop", "softDrop", "boolean hold()",
              "gravityDelayMs", "clearFullRows")))
    check("Tetris versioned save includes board, active piece, held piece, preview queue and PRNG state",
          "TETRIS1" in tetris_engine and "randomState" in tetris_engine
          and "nextQueue" in tetris_engine and "public static TetrisEngine restore" in tetris_engine
          and "mochi_tetris_game" in tetris_store and "SettingsStore.AUTO_SAVE" in tetris_store
          and "best." in tetris_store)
    check("Tetris gameplay connects touch controls, ghost landing preview and accessible actions",
          "handleBoardTouch" in tetris_screen and "ghostY()" in tetris_screen
          and "Move piece left" in tetris_screen and "Rotate clockwise" in tetris_screen
          and "Hard drop" in tetris_screen and "Hold piece" in tetris_screen
          and "setMinHeight(dp(48))" in tetris_screen)
    check("Tetris responds to live animation preferences and Mochi companion events",
          "SettingsStore.reducedMotion(activity)" in tetris_screen
          and 'gameKey("tetris", "animations")' in tetris_screen
          and "MochiCompanionBrain.Game.TETRIS" in tetris_screen
          and "MochiCompanionBrain.Event.FOUR_LINE_CLEAR" in tetris_screen
          and "MochiCompanionBrain.Event.STACK_HIGH" in tetris_screen)
    check("Tetris uses existing difficulty choices and accurate local score settings",
          'gameKey("tetris", "difficulty")' in tetris_screen
          and '"Chill", "Standard", "Fast"' in tetris_catalog
          and "High score and cleared-line records are stored locally" in tetris_catalog
          and "Automatic saves preference" in tetris_catalog)
    check("Tetris is wired to its typed arcade route and Activity lifecycle",
          "route.game() == ArcadeNavigator.GameId.TETRIS" in tetris_activity
          and "new TetrisGameScreen" in tetris_activity and "STATE_TETRIS_GAME" in tetris_activity
          and "tetrisGameScreen.pauseForLifecycle()" in tetris_activity
          and "tetrisGameScreen.shutdown()" in tetris_activity
          and 'startGameMusic(this, "tetris")' in tetris_activity)
    check("Tetris event sounds are tied to actual landing, line-clear and level-up events",
          "playTetrisBlockLand" in tetris_screen and "playTetrisLineClear" in tetris_screen
          and "playTetrisLevelUp" in tetris_screen and "lastPieceLocked()" in tetris_screen
          and "lastClearedLines()" in tetris_screen and "lastLevelUp()" in tetris_screen)
    check("Tetris JVM tests cover seven-bag, movement, rotation, drops, hold, scoring, levels and saves",
          all(name in tetris_tests for name in (
              "sevenBagContainsEachTetrominoExactlyOnceBeforeRepeating",
              "horizontalAndVerticalMovementRespectBoardEdges",
              "rotationUsesSafeWallKicksAndNeverOverlapsLockedCells",
              "softDropMovesOneCellAndHardDropLocksAtGhostPosition",
              "holdCanBeUsedOnceUntilThePieceLocks",
              "oneTwoThreeAndFourLineClearsUseTraditionalScoring",
              "tenthClearedLineAdvancesLevelAndGravityAccelerates",
              "holdAndNextQueueRestoreExactly", "pauseStopsInputAndGravityUntilResumed",
              "invalidAndCollidingSavesAreRejected")))
    check("Tetris specification documents offline privacy, state, input and audio",
          all(term in tetris_spec for term in (
              "10 × 20", "seven-bag", "Automatic saves", "TalkBack",
              "Peak Performance", "CC0", "No account access", "loop")))
except Exception as exc:
    check("Goal 08 Tetris source and specification validate", False, str(exc))

# Shared press feedback must honour the live Reduced Motion preference.
try:
    arcade_components = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeComponents.java").read_text()
    check("shared press motion respects the live Reduced Motion preference",
          "SettingsStore.reducedMotion(context)" in arcade_components
          and "target.setScaleX(1f)" in arcade_components
          and "target.setTranslationY(0f)" in arcade_components)
except Exception as exc:
    check("shared press motion source validates", False, str(exc))

# Restored/synthetic 4096 boards must not generate and discard a random starting board.
try:
    game_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Engine.java").read_text()
    game_engine_tests = (ROOT / "android/app/src/test/java/com/homehost/redmipad/Game4096EngineTest.java").read_text()
    check("4096 restore and board fixtures do not consume discarded random spawns",
          "private Game4096Engine(Random random, int fourTileChancePercent, boolean initializeNewGame)" in game_engine_source
          and "new Game4096Engine(random, fourTileChancePercent, false)" in game_engine_source
          and "restoreAndBoardFixturesDoNotConsumeRandomNumbersBeforePlay" in game_engine_tests)
except Exception as exc:
    check("4096 constructor efficiency source validates", False, str(exc))

# Runtime audio for the six implemented games: 33 curated PlinkFX CC0 OGG effects.
try:
    audio_controller = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MochiAudioController.java").read_text()
    runtime_manifest = json.loads((audio_root / "runtime-manifest.json").read_text())
    runtime_sfx_manifest = json.loads((audio_root / "runtime-sfx/manifest.json").read_text())
    audio_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MochiAudioControllerTest.java").read_text()
    raw_dir = ROOT / "android/app/src/main/res/raw"

    runtime_effects = runtime_sfx_manifest.get("effects", [])
    runtime_effect_names = [f"{effect.get('resourceName', '')}.ogg" for effect in runtime_effects]
    runtime_manifest_effect_names = [
        Path(item.get("file", "")).stem
        for item in runtime_manifest.get("sharedUi", [])
        if item.get("file") != "startup_mochi_puff.wav"
    ] + [
        Path(effect.get("file", "")).stem
        for game in runtime_manifest.get("games", [])
        for effect in game.get("effects", [])
    ]
    expected_music = [
        "music_4096_quiet_gears.ogg", "music_maze_moonwell_glade.ogg",
        "music_tetris_peak_performance.mp3", "music_snake_harmony_in_the_mists.mp3",
        "music_minesweeper_dark_woods.ogg", "music_sudoku_slow_stride.ogg",
    ]
    expected_raw = [
        *runtime_effect_names,
        "startup_mochi_puff.wav",
        *expected_music,
    ]
    missing_raw = [name for name in expected_raw if not (raw_dir / name).is_file()]
    invalid_wav = []
    for name in [name for name in expected_raw if name.endswith(".wav")]:
        data = (raw_dir / name).read_bytes()
        if len(data) < 44 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
            invalid_wav.append(name)
    invalid_ogg = []
    for name in [name for name in expected_raw if name.endswith(".ogg")]:
        with (raw_dir / name).open("rb") as stream:
            if stream.read(4) != b"OggS":
                invalid_ogg.append(name)
    invalid_mp3 = []
    for name in [name for name in expected_raw if name.endswith(".mp3")]:
        with (raw_dir / name).open("rb") as stream:
            prefix = stream.read(3)
            valid_frame = len(prefix) >= 2 and prefix[0] == 0xFF and (prefix[1] & 0xE0) == 0xE0
            if prefix != b"ID3" and not valid_frame:
                invalid_mp3.append(name)
    check("runtime SFX manifest contains 33 unique PlinkFX CC0 OGG resources",
          len(runtime_effects) == 33
          and len(set(runtime_effect_names)) == 33
          and all(effect.get("license") == "CC0-1.0"
                  and effect.get("sourcePath", "").startswith("sounds/plinkfx/")
                  and effect.get("path", "").endswith(".ogg")
                  for effect in runtime_effects))
    check("runtime manifest references exactly the 33 curated OGG effects",
          len(set(runtime_manifest_effect_names)) == 33
          and set(runtime_manifest_effect_names) == {Path(name).stem for name in runtime_effect_names})
    check("runtime audio resources include PlinkFX UI/game effects, Mochi startup and six soundtracks",
          not missing_raw and not invalid_wav and not invalid_ogg and not invalid_mp3,
          f"missing={missing_raw}; invalid WAV={invalid_wav}; invalid OGG={invalid_ogg}; invalid MP3={invalid_mp3}")
    runtime_games = {item.get("game"): item for item in runtime_manifest.get("games", [])}
    check("runtime manifest records all six integrated game modules and event audio",
          runtime_manifest.get("status") == "SIX_GAME_MODULES_INTEGRATED_AUDIO_CONNECTED"
          and set(runtime_games) == {"4096", "Maze", "Tetris", "Snake", "Sudoku", "Minesweeper"}
          and all(runtime_games[name].get("status") == "INTEGRATED_GAMEPLAY"
                  for name in ("4096", "Maze", "Tetris", "Snake", "Sudoku", "Minesweeper"))
          and not any("Sudoku" in item and "paid" in item
                      for item in runtime_manifest.get("notActivated", [])))
    check("audio controller bounds separate SoundPools and streams looped music asynchronously",
          "setMaxStreams(4)" in audio_controller and "setOnLoadCompleteListener" in audio_controller
          and "prepareAsync()" in audio_controller and "setLooping(true)" in audio_controller
          and "AudioFocusRequest.Builder" in audio_controller and "fadeMusicTo" in audio_controller)
    merge_profile = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MergeAudioProfile.java").read_text()
    merge_profile_test = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MergeAudioProfileTest.java").read_text()
    check("4096 merge voice rises for each doubling and saturates safely",
          all(term in merge_profile for term in (
              "BASE_RATE", "RATE_PER_DOUBLING", "BASE_INTENSITY",
              "INTENSITY_PER_DOUBLING", "MAX_RATE", "usesLargeSample"))
          and all(term in merge_profile_test for term in (
              "everyDoublingValueReceivesItsOwnRisingPitchAndIntensity",
              "highValuesSaturateWithinSoundPoolLimits",
              "invalidAndNonMergeValuesDoNotCreateProfiles")))
    check("audio applies global mute, category levels and per-game overrides",
          all(term in audio_controller for term in ("SettingsStore.MASTER_MUTE",
              "SettingsStore.UI_VOLUME", "SettingsStore.GAME_MUSIC", "SettingsStore.GAME_EFFECTS",
              'gameKey(gameId, "music_volume")', 'gameKey(gameId, "effects_volume")')))
    activity_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    store_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsStore.java").read_text()
    settings_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsActivity.java").read_text()
    game_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java").read_text()
    maze_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java").read_text()
    tetris_audio = (ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java").read_text()
    check("music is routed only to implemented game routes and released with Activity lifecycle",
          'startGameMusic(this, "4096")' in activity_audio
          and 'startGameMusic(this, "maze")' in activity_audio
          and 'startGameMusic(this, "tetris")' in activity_audio
          and 'startGameMusic(this, "snake")' in activity_audio
          and 'startGameMusic(this, "sudoku")' in activity_audio
          and 'startGameMusic(this, "minesweeper")' in activity_audio
          and "pauseForLifecycle(this)" in activity_audio
          and "MochiAudioController.release(this)" in activity_audio
          and "playStartupPuff" in activity_audio)
    check("4096 and Maze gameplay cues use the game-effects bus without generic UI stacking",
          "performHapticOnly(boardFrame)" in game_audio and "play4096Merge" in game_audio
          and "play4096Victory" in game_audio and "play4096NoMoves" in game_audio
          and "play4096Undo" in game_audio
          and "performHapticOnly(boardView)" in maze_audio and "playMazeStep" in maze_audio
          and "playMazeGoalReached" in maze_audio and "playMazeBlocked" in maze_audio)
    check("Tetris cues are emitted only on piece lock, line clear and level-up events",
          all(term in tetris_audio for term in (
              "playTetrisBlockLand", "playTetrisLineClear", "playTetrisLevelUp",
              "lastPieceLocked()", "lastClearedLines()", "lastLevelUp()")))
    snake_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeEngine.java").read_text()
    snake_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java").read_text()
    snake_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/SnakeEngineTest.java").read_text()
    check("Snake rules cover queued turns, tail-vacating collision, speed progression and validated saves",
          all(term in snake_engine_source for term in (
              "WIDTH = 20", "HEIGHT = 22", "queueDirection", "collisionLimit",
              "lastSpeedUp", "serialize()", "restore(String encoded)", "nextRandomInt"))
          and all(term in snake_test_source for term in (
              "directionQueueRejectsImmediateReverse", "ordinaryMoveMayEnterTheTailCell",
              "selfCollisionEndsRun", "savedRandomStateContinuesTheSameFoodSequence",
              "malformedOrInconsistentSavesAreRejected")))
    check("Snake screen connects swipe, D-pad, keyboard, TalkBack, companion and real audio events",
          all(term in snake_screen_source for term in (
              "playSnakeFoodPickup", "playSnakeGrowth", "playSnakeWallBump",
              "MochiCompanionBrain.Game.SNAKE", "handleBoardTouch", "onKeyDown",
              "AccessibilityNodeInfo.AccessibilityAction", "pauseForRouteChange",
              "SnakeStore.saveProgress")))
    queued_audio_events = (
        "playSudokuCellSelect", "playSudokuInvalid", "playSudokuSolved",
        "playMinesweeperReveal", "playMinesweeperFlag", "playMinesweeperMineHit",
        "playMinesweeperBoardCleared",
    )
    check("Sudoku and Minesweeper game-event APIs are registered in the shared controller",
          all(term in audio_controller for term in queued_audio_events)
          and "float intensityMultiplier, float playbackRate" in audio_controller)
    sudoku_audio_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java").read_text()
    minesweeper_audio_screen = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java").read_text()
    check("Sudoku and Minesweeper emit sound effects from actual gameplay events",
          all(term in sudoku_audio_screen for term in (
              "playSudokuInvalid", "playSudokuCellSelect", "playSudokuSolved"))
          and all(term in minesweeper_audio_screen for term in (
              "playMinesweeperFlag", "playMinesweeperMineHit",
              "playMinesweeperBoardCleared", "playMinesweeperReveal")))
    check("UI sound effects are separate from preference-gated haptics and settings apply live",
          "MochiAudioController.playUiTap" in store_audio and "performHapticOnly" in store_audio
          and "playUiToggle" in settings_audio and "playUiSelect" in settings_audio
          and "refreshVolumes" in settings_audio)
    check("audio volume composition tests cover mute, scaling and clamping",
          "effectiveVolumeCombinesGlobalAndPerGameLevels" in audio_test
          and "effectiveVolumeClampsOutOfRangePreferences" in audio_test
          and "effectivePercent" in audio_test)
    music_manifest = json.loads((audio_root / "music/manifest.json").read_text())
    music_tracks = {track.get("game"): track for track in music_manifest.get("tracks", [])}
    check("music manifest records six distinct integrated CC0 game tracks",
          music_manifest.get("status") == "SIX_GAME_TRACKS_INTEGRATED"
          and len(music_tracks) == 6
          and all(music_tracks[name].get("status") == "INTEGRATED_RUNTIME"
                  for name in ("4096", "maze", "tetris", "snake", "sudoku", "minesweeper"))
          and music_tracks["sudoku"].get("sourceUrl") == "https://opengameart.org/content/slow-stride"
          and music_tracks["sudoku"].get("licence") == "CC0 1.0")
except Exception as exc:
    check("runtime audio integration and resource manifest validate", False, str(exc))


# Goals 10–11 — completed native Sudoku and Minesweeper modules.
try:
    sudoku_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuEngine.java").read_text()
    sudoku_store_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuStore.java").read_text()
    sudoku_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java").read_text()
    sudoku_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/SudokuEngineTest.java").read_text()
    mine_engine_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperEngine.java").read_text()
    mine_store_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperStore.java").read_text()
    mine_screen_source = (ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java").read_text()
    mine_test_source = (ROOT / "android/app/src/test/java/com/homehost/redmipad/MinesweeperEngineTest.java").read_text()
    arcade_activity = (ROOT / "android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java").read_text()
    game_catalog = (ROOT / "android/app/src/main/java/com/homehost/redmipad/SettingsCatalog.java").read_text()
    colors_root = ET.parse(ROOT / "android/app/src/main/res/values/game_draft_colors.xml").getroot()
    color_names = {entry.get("name") for entry in colors_root.findall("color")}
    sudoku_color_refs = set(re.findall(r"R\.color\.(sudoku_[a-z0-9_]+)", sudoku_screen_source))
    mine_color_refs = set(re.findall(r"R\.color\.(mine_[a-z0-9_]+)", mine_screen_source))
    check("Sudoku engine generates unique seeded 9x9 puzzles and supports notes, hints and mistake detection",
          all(term in sudoku_engine_source for term in (
              "SIZE = 9", "countSolutions(puzzle, 2) == 1",
              "candidateMaskAt", "toggleNote", "revealHint",
              "mistakeCount", "SDK1", "restore(String encoded)")))
    check("Sudoku local store respects Auto Save and records difficulty best solve times",
          all(term in sudoku_store_source for term in (
              "SettingsStore.AUTO_SAVE", "best_seconds.",
              "loadElapsedSeconds", "recordSolved", "clearActiveGame")))
    check("Sudoku screen uses the shared companion, accessible board, timer and real game audio",
          all(term in sudoku_screen_source for term in (
              "MochiCompanionBrain.Game.SUDOKU", "MochiCompanionView.Placement.LOWER_DOCK",
              "ACTION_SELECT_CELL_BASE", "checkBoard", "toggleNote",
              "pauseForLifecycle", "shutdown", "playSudokuSolved")))
    check("Sudoku JVM tests cover uniqueness, fixed clues, candidate notes, mistakes, hints and saves",
          all(term in sudoku_test_source for term in (
              "generatedPuzzleHasAValidUniqueSolutionAndKeepsItsSeed",
              "fixedCluesCannotBeChangedAndDuplicateEntriesAreRejected",
              "notesUseOnlyCandidatesAndCanBeToggledOff",
              "nonConflictingWrongEntryIsAcceptedAndMarkedAsMistake",
              "hintFillsAnEmptyCellWithItsSolutionValue",
              "saveRestorePreservesCluesValuesNotesAndRejectsCorruption")))
    check("Minesweeper engine provides standard presets, safe first-click, flood fill, flags, chording and versioned saves",
          all(term in mine_engine_source for term in (
              "rowsForDifficulty", "minesForDifficulty", "initializeBoard",
              "Math.abs(row - safeRow) <= 1", "ArrayDeque<Integer>",
              "toggleFlag", "private int chord(", "RESULT_EXPLODED",
              "RESULT_WON", "MNS1", "restore(String encoded)")))
    check("Minesweeper local store respects Auto Save and records best clear times and wins",
          all(term in mine_store_source for term in (
              "SettingsStore.AUTO_SAVE", "best_seconds.", "wins.",
              "loadElapsedSeconds", "recordWin", "clearActiveGame")))
    check("Minesweeper screen integrates reveal/flag modes, pan, accessibility, timer and Mochi",
          all(term in mine_screen_source for term in (
              "MochiCompanionBrain.Game.MINESWEEPER",
              "MochiCompanionView.Placement.LOWER_DOCK",
              "Mode: Reveal", "Mode: Flag", "HorizontalScrollView",
              "updateBoardSizeIfNeeded", "ACTION_REVEAL_CELL_BASE",
              "pauseForLifecycle", "shutdown", "playMinesweeperBoardCleared")))
    check("Minesweeper board has explicit natural measurement and OEM-safe Canvas drawing",
          "setWillNotDraw(false)" in mine_screen_source
              and "setLayerType(View.LAYER_TYPE_SOFTWARE, null)" in mine_screen_source
              and "setMeasuredDimension(dp(engine.columns() * CELL_DP), dp(engine.rows() * CELL_DP))"
                  in mine_screen_source)
    check("Sudoku generation runs on a cancellable background worker instead of blocking the UI thread",
          all(term in sudoku_screen_source for term in (
              "Executors.newSingleThreadExecutor", "PUZZLE_GENERATOR.submit",
              "Process.THREAD_PRIORITY_BACKGROUND", "task.cancel(true)",
              "PENDING_STATE_VERSION", "generatingPuzzle"))
          and "throw new CancellationException" in sudoku_engine_source
          and "interruptedWorkerCancelsGenerationImmediately" in sudoku_test_source)

    check("Minesweeper JVM tests cover presets, safe opening, flags, flood, chording, loss, win and restore",
          all(term in mine_test_source for term in (
              "presetsMatchTheClassicBoardSizesAndMineCounts",
              "firstRevealAlwaysHasAnEmptySafeThreeByThreeOpening",
              "flagsCanBePlacedBeforeTheFirstRevealAndPersist",
              "floodFillRevealsAConnectedEmptyRegion",
              "correctChordRevealsUnflaggedNeighbours",
              "mineHitEndsTheRoundRevealsMinesAndCanBeRestored",
              "clearingEverySafeCellWinsAndCanRestart")))
    check("Sudoku and Minesweeper are registered, saved and lifecycle-managed in the arcade Activity",
          all(term in arcade_activity for term in (
              "new SudokuGameScreen", "new MinesweeperGameScreen",
              "STATE_SUDOKU_GAME", "STATE_MINESWEEPER_GAME",
              "pauseForLifecycle()", "saveState()", "shutdown()")))
    check("Sudoku and Minesweeper have live difficulty and local-record Settings descriptions",
          all(term in game_catalog for term in (
              "Beginner", "Fastest solve times are stored locally",
              "Fastest clear times and total wins are stored locally",
              "exact mine layout, flags")))
    check("new puzzle-game colour tokens parse and all screen colour references are defined",
          sudoku_color_refs.issubset(color_names)
          and mine_color_refs.issubset(color_names)
          and len(sudoku_color_refs) >= 8 and len(mine_color_refs) >= 6,
          "Missing: " + ", ".join(sorted((sudoku_color_refs | mine_color_refs) - color_names)))
    resource_manifest = json.loads((ROOT / "assets/games/resource-manifest.json").read_text())
    check("game resource manifest marks the full six-game library integrated",
          resource_manifest.get("status") == "SIX_NATIVE_GAME_MODULES_IMPLEMENTED_RUNTIME_AUDIO_CONNECTED"
          and all(entry.get("implementationStatus", "").endswith("NATIVE_MODULE_IMPLEMENTED")
                  for entry in resource_manifest.get("games", []))
          and all(entry.get("audioPlaybackStatus") == "INTEGRATED_RUNTIME"
                  for entry in resource_manifest.get("games", [])))
except Exception as exc:
    check("Goals 10–11 completed puzzle-game source and integration validate", False, str(exc))

# Device performance baseline — Galaxy M06 5G / original Redmi Pad.
try:
    game_screen_paths = {
        "4096": ROOT / "android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java",
        "maze": ROOT / "android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java",
        "tetris": ROOT / "android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java",
        "snake": ROOT / "android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java",
        "sudoku": ROOT / "android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java",
        "minesweeper": ROOT / "android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java",
    }
    game_screens = {name: path.read_text() for name, path in game_screen_paths.items()}
    manifest_root = ET.parse(ROOT / "android/app/src/main/AndroidManifest.xml").getroot()
    android_ns = "{http://schemas.android.com/apk/res/android}"
    application = manifest_root.find("application")
    check("game screens use hardware Canvas by default with a bounded Minesweeper compatibility fallback",
          all("setLayerType(View.LAYER_TYPE_SOFTWARE" not in source
              for name, source in game_screens.items() if name != "minesweeper")
          and "setLayerType(View.LAYER_TYPE_SOFTWARE, null)" in game_screens["minesweeper"]
          and application is not None
          and application.get(android_ns + "hardwareAccelerated") == "true")
    check("Tetris and Snake cell drawing avoids per-cell RectF allocations",
          "new RectF(" not in game_screens["tetris"]
          and "new RectF(" not in game_screens["snake"])
    check("Maze reuses one arrow-head Path across board draws",
          "private final Path arrowHeadPath = new Path();" in game_screens["maze"]
          and "arrowHeadPath.reset();" in game_screens["maze"]
          and game_screens["maze"].count("new Path()") == 1)
    check("application does not request a larger heap for the six-game layer",
          application is not None and application.get(android_ns + "largeHeap") != "true")
except Exception as exc:
    check("target-device game performance baseline validates", False, str(exc))

for name, ok, detail in checks:
    print(("PASS" if ok else "FAIL") + "  " + name + (f" — {detail}" if detail and not ok else ""))
print(f"\n{sum(ok for _, ok, _ in checks)}/{len(checks)} checks passed")
sys.exit(1 if failures else 0)
