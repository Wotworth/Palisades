package io.github.wotworth.palisades

/**
 * Every tunable value in one place (REQ section 0). Nothing else may hard-code the viewpoint, the
 * season dates, colours or layout numbers.
 */
object PalisadesTokens {

    // ---- Viewpoint (VPT) ---------------------------------------------------------------------------

    /**
     * VPT-01: the one place the viewpoint lives. Hastings-on-Hudson waterfront. If it changes, rerun
     * tools/horizon/make_horizon.py with the same values so assets/horizon.csv matches.
     */
    object Viewpoint {
        const val LAT = 40.995
        const val LON = -73.886
        /** Eye height above the river surface, metres (the horizon script's --eye). */
        const val EYE_M = 2.0
        const val ZONE = "America/New_York"
        const val HORIZON_ASSET = "horizon.csv"
    }

    // ---- Terrain (TER) -----------------------------------------------------------------------------

    object Terrain {
        /**
         * TER-07 (Chris, 11 Dec): the real tree line on the cliff top, which the bare-earth elevation data
         * lacks, as a constant angle added to the terrain horizon all year. The drawn trees are this tall.
         */
        const val TREE_LINE_DEG = 0.5
    }

    // ---- Sun (SUN) ---------------------------------------------------------------------------------

    object Sun {
        /** SUN-02: the path is sampled every minute. */
        const val STEP_MIN = 1L
        /** The Sun's mean semi-diameter at 1 AU, degrees (scaled by the actual distance). */
        const val SEMI_DIAMETER_AU_DEG = 0.266563
        /** Root finding for sunset / behind-the-cliffs times, seconds. */
        const val ROOT_TOLERANCE_S = 1.0
    }

    // ---- Tile geometry (TIL), in epx: 1 epx = window width / 360 (wp-launcher design-values.md) -----

    object Tile {
        const val EPX_PER_WIDTH = 360f
        const val MEDIUM = 114f
        const val WIDE = 232f
        const val LARGE = 232f
        /** The launcher's label: Regular 12 epx, x = 8, baseline 8 epx above the bottom. */
        const val TEXT_SIZE = 12f
        const val TEXT_X = 8f
        const val TEXT_BASELINE_FROM_BOTTOM = 8f
        /** The river band under the waterline, which holds the text line. */
        const val RIVER_BAND = 24f
        const val RIVER_BAND_LARGE = 30f
    }

    /**
     * DIR-A / DIR-C: one fixed window for the whole year, so the arc's growth and shrinkage shows.
     * Equal angular scale on both axes: the scale is the tile width over the azimuth span.
     */
    object FullAfternoon {
        const val AZ_FROM = 172.0
        const val AZ_TO = 312.0
        /**
         * The waterline sits as high as lets the year's highest Sun (72.5 deg in June) fit with this
         * margin, so medium and large tiles don't waste sky; the wide tile can't fit it and cuts the top.
         */
        const val EL_MAX = 73.5
        const val TOP_MARGIN = 6f
    }

    /**
     * DIR-B: zoomed on the last part of the day. The window follows today's crossing point
     * (CROSSING_X across the tile) and spans AZ_SPAN degrees, equal scale; the path starts HOURS
     * before the Sun goes behind the cliffs and is cut where it leaves the window.
     */
    object LastHours {
        const val HOURS = 3.0
        const val AZ_SPAN_MEDIUM = 22.0
        const val AZ_SPAN_WIDE = 36.0
        const val AZ_SPAN_LARGE = 32.0
        const val CROSSING_X = 0.70
    }

    /**
     * DIR-D (Chris's pick, 11 Dec, with the solstice paths): the whole run of the cliffs where the Sun
     * goes behind them through the year, from far enough south that December's afternoon fits, in one fixed
     * window, so the crossing point walks along the cliff line between the solstice marks like a
     * calendar. The vertical scale is deliberately VERTICAL_EXAGGERATION x the horizontal one so the
     * cliffs read; the arc is steeper than seen.
     */
    object HorizonCalendar {
        const val AZ_FROM = 200.0
        const val AZ_TO = 314.0
        const val VERTICAL_EXAGGERATION = 2.0
        /** Tick marks on the cliff line: the solstices and equinoxes' crossing points. */
        const val TICK_LENGTH = 4f
    }

    // ---- Colours (VIS) ---------------------------------------------------------------------------

    object Colors {
        /**
         * The default tile colour (Chris, 11 Dec: "default to a green theme"): Windows 10's green, as his
         * solid Start tiles are. The launcher passes the tile's own colour when it has one.
         */
        const val ACCENT = 0xFF10893EL
        const val TEXT = 0xFFFFFFFFL
        /** The waterline under the cliffs: white. */
        const val WATERLINE_ALPHA = 0.18f
        const val PATH_ALPHA = 0.92f
        const val PATH_BELOW_ALPHA = 0.32f
        const val REFERENCE_ALPHA = 0.30f
        const val SUN = 0xFFFFF3C4L
    }

    /**
     * Light and depth (Chris, 11 Dec: don't keep to flat Metro where it makes the scene look like a
     * cartoon). The sky darkens upward and lightens to the horizon, with a warm glow around the Sun
     * (or where it went down); the Sun glows; the cliffs are a backlit silhouette, hazier where they
     * are farther away, with light along the treetops near the Sun; the water reflects the sky and
     * glitters under the Sun. Amounts are 0..1 alphas or shares toward white/black/the glow colour.
     */
    object Light {
        const val SKY_TOP_DARKEN = 0.30f
        const val SKY_HORIZON_LIGHTEN = 0.14f
        const val GLOW = 0xFFFFC870L
        /** The sunset glow at full strength (the Sun low), and its radius as a share of the tile width. */
        const val GLOW_ALPHA = 0.55f
        const val GLOW_RADIUS = 0.65f
        /** A warm band along the horizon at full glow, this share of the tile height. */
        const val HORIZON_BAND_ALPHA = 0.22f
        const val HORIZON_BAND = 0.35f
        /** The glow is full with the Sun at or below this elevation, and fades to [GLOW_MIN] by [GLOW_FADE_EL]. */
        const val GLOW_FULL_EL = 4.0
        const val GLOW_FADE_EL = 35.0
        const val GLOW_MIN = 0.3f
        /** The Sun's halo: radius as a multiple of the dot's, and its alpha at the centre. */
        const val HALO_RADIUS = 3.2f
        const val HALO_ALPHA = 0.55f
        /** The cliffs: black over the sky, and up to this much haze toward the horizon sky with distance. */
        const val CLIFF_DARKEN = 0.55f
        const val CLIFF_HAZE_MAX = 0.28f
        const val CLIFF_HAZE_NEAR_M = 1600.0
        const val CLIFF_HAZE_FAR_M = 3200.0
        /** Light along the treetops near the Sun (backlight): alpha, and how far it reaches, degrees of azimuth. */
        const val RIM_ALPHA = 0.55f
        const val RIM_REACH_DEG = 14.0
        const val RIM_EPX = 0.45f
        /** The water: how dark the far water is, how much sky it reflects nearer, the cliffs' reflection. */
        const val WATER_FAR_DARKEN = 0.5f
        const val WATER_NEAR_DARKEN = 0.18f
        const val REFLECTION_ALPHA = 0.55f
        /** The glitter path under the Sun: dashes this far apart (epx), this bright at full glow. */
        const val GLITTER_STEP = 0.9f
        const val GLITTER_ALPHA = 0.7f
        /** Faint ripples across the water. */
        const val RIPPLE_ALPHA = 0.06f
        /** Text shadow for legibility over the water: alpha and blur in epx. */
        const val TEXT_SHADOW_ALPHA = 0.45f
        const val TEXT_SHADOW_BLUR = 1.5f
    }

    object Strokes {
        const val PATH = 1.6f
        const val PATH_LARGE = 2.0f
        const val REFERENCE = 1.0f
        const val DASH_ON = 2.5f
        const val DASH_OFF = 2.5f
        const val SUN_RADIUS = 3.6f
        const val SUN_RADIUS_LARGE = 4.6f
        const val MARKER_RADIUS = 2.4f
        const val MARKER_STROKE = 1.2f
    }

    // ---- Seasons (SEA) ---------------------------------------------------------------------------

    /**
     * SEA-02: the one table of stage dates (lower Hudson Valley). Each channel is a list of
     * (month, day, value 0..1) keyframes; values blend linearly by day of year and wrap at New Year.
     * Chris tunes these later.
     */
    object Stages {
        /** How much canopy the cliff-top trees carry (0 bare, 1 full). Leaf-out late April to mid May; leaf drop to mid November. */
        val CANOPY = listOf(
            Triple(4, 20, 0.0), Triple(5, 15, 1.0), Triple(10, 28, 1.0), Triple(11, 15, 0.0),
        )
        /** Green from pale spring green (0) to deep summer green (1). */
        val GREEN_DEPTH = listOf(
            Triple(4, 25, 0.0), Triple(6, 5, 1.0), Triple(9, 30, 1.0), Triple(10, 1, 1.0),
        )
        /** Fall colour (0 green, 1 peak): turning from late September, peak around late October. */
        val FALL_COLOR = listOf(
            Triple(9, 20, 0.0), Triple(10, 24, 1.0), Triple(11, 20, 1.0), Triple(12, 1, 0.0),
        )
        /** A few falling leaves around peak colour and leaf drop. */
        val FALLING_LEAVES = listOf(
            Triple(10, 5, 0.0), Triple(10, 25, 1.0), Triple(11, 12, 1.0), Triple(11, 22, 0.0),
        )
        /**
         * Snow on the trees and the talus (Chris, 11 Dec): from the start of December, full from 12 December
         * to the end of February (Chris, 13 Dec: "make the snow on the trees more visible").
         */
        val SNOW = listOf(
            Triple(12, 1, 0.0), Triple(12, 12, 1.0), Triple(2, 28, 1.0), Triple(3, 25, 0.0),
        )
        /** Spring (Chris, 11 Dec): light green tips as the buds break, before the canopy fills in. */
        val TIPS = listOf(
            Triple(3, 28, 0.0), Triple(4, 18, 1.0), Triple(5, 8, 1.0), Triple(5, 25, 0.0),
        )
        /** Spring (Chris, 11 Dec): pink blossom tips (redbud, cherry), mid April to early May. */
        val BLOSSOM = listOf(
            Triple(4, 5, 0.0), Triple(4, 22, 1.0), Triple(5, 3, 1.0), Triple(5, 14, 0.0),
        )
        /** Ice floes on the river, midwinter only. */
        val ICE = listOf(
            Triple(12, 20, 0.0), Triple(1, 20, 1.0), Triple(2, 20, 1.0), Triple(3, 15, 0.0),
        )

        /**
         * SEA-05 (directions B and D): the sky colour leans toward a tint by this amount: cooler in
         * winter, a touch fresh in spring, none in high summer, warmer in fall. Keyframes of
         * (month, day, tint, amount); tint and amount both blend by day of year.
         */
        val PALETTE_SHIFT = listOf(
            PaletteKey(1, 15, SeasonColors.WINTER_TINT, 0.16), PaletteKey(3, 20, SeasonColors.WINTER_TINT, 0.06),
            PaletteKey(5, 10, SeasonColors.SPRING_TINT, 0.08), PaletteKey(7, 15, SeasonColors.SPRING_TINT, 0.0),
            PaletteKey(9, 10, SeasonColors.FALL_TINT, 0.04), PaletteKey(10, 25, SeasonColors.FALL_TINT, 0.16),
            PaletteKey(11, 25, SeasonColors.FALL_TINT, 0.08), PaletteKey(12, 20, SeasonColors.WINTER_TINT, 0.14),
        )
    }

    data class PaletteKey(val month: Int, val day: Int, val tint: Long, val amount: Double)

    /**
     * SEA-01 colours. Muted, as a forest looks from 2 km away (Chris, 11 Dec: "less cartoonish"), and
     * hazed toward the sky by [Decorations.HAZE] at draw time.
     */
    object SeasonColors {
        const val BARE_TREE = 0xFF8C847BL
        const val SPRING_GREEN = 0xFFA9C47FL
        const val SUMMER_GREEN = 0xFF4E8242L
        /** Spring tips: light yellow-green buds, and pink blossom. */
        const val SPRING_TIP_GREEN = 0xFFC2DA86L
        const val BLOSSOM_PINK = 0xFFF0A3C8L
        /** Fall canopy tones, picked per crown: rust, ochre, burgundy, gold, olive-brown, orange. */
        val FALL = longArrayOf(0xFFB4542AL, 0xFFC9973AL, 0xFF7E2E2AL, 0xFFD4B04AL, 0xFF8A6B32L, 0xFFC46A2EL)
        const val SNOW = 0xFFF2F5F9L
        const val ICE = 0xFFE4EDF5L
        /** SEA-05 tints the sky leans toward. */
        const val WINTER_TINT = 0xFF7F9CB8L
        const val SPRING_TINT = 0xFF5FB07AL
        const val FALL_TINT = 0xFFC8742EL
    }

    /**
     * ANI-01 (Chris, 11 Dec): the one-time gentle animation when the tile refreshes. The Sun dot glides
     * along the arc from where it was at the last refresh to where it is now (ease-out), and in fall the
     * falling leaves drift down a little. Nothing else moves, and nothing moves between refreshes.
     */
    object Animation {
        const val DURATION_MS = 1500L
        /** ANI-01: pictures the app draws for the glide (the last one is the new tile); the launcher plays them over DURATION_MS. */
        const val GLIDE_FRAMES = 20
        const val LEAF_DRIFT_EPX = 3f
        const val LEAF_TURN_DEG = 25f
    }

    object Decorations {
        /**
         * The forest edge on the cliff top (Chris, 11 Dec: "more professional"): thin vertical strips at
         * fixed azimuths, this wide in epx; crowns (the top edge's bumps) and patches (groups of trees that
         * leaf out and turn together) this wide. Tree height is TER-07's tree line, clamped in epx.
         */
        const val STRIP_EPX = 0.4f
        const val CROWN_EPX = 1.6f
        const val PATCH_EPX = 9f
        const val TREE_MIN_EPX = 1.6f
        const val TREE_MAX_EPX = 4.2f
        /** The drawn trees' height as a multiple of the true tree line (1 = true height). */
        const val TREE_DRAW_SCALE = 1.0f
        /** Fine texture on the top edge (share of the tree height): twiggy when bare, smoother in leaf. */
        const val BARE_TEXTURE = 0.16f
        const val LEAF_TEXTURE = 0.07f
        /** Lightness jitter between strips, so the canopy has texture rather than one flat colour. */
        const val STRIP_TONE_JITTER = 0.06f
        /** Fall: the width in epx over which the colour moves from one tree's to the next. */
        const val FALL_TREE_EPX = 3.2f
        /** The top part of each tree (share of its height), a little lighter, and where tips, blossom and snow show. */
        const val TIP_SHARE = 0.45f
        const val TIP_LIGHTEN = 0.1f
        /** Spring: share of the forest edge in pink blossom at its peak. */
        const val BLOSSOM_SHARE = 0.5f
        /** Winter: how white the snow makes the tree tops and the rest of the trees at full snow. */
        const val SNOW_ON_TIPS = 1f
        const val SNOW_ON_BODY = 0.55f
        /** Winter: the snow-covered top part of each tree at full snow (share of its height). */
        const val SNOW_TIP_SHARE = 0.75f
        /** Winter: how much of the distance haze the snow keeps (it is bright, so it reads through the haze). */
        const val SNOW_HAZE = 0.15f
        /** Winter: snow lying on the cliff top just below the trees, this deep in epx and this opaque at full snow. */
        const val SNOW_LEDGE_EPX = 3f
        const val SNOW_LEDGE_ALPHA = 0.75f
        /** Distance haze: tree, snow and leaf colours move this far toward the sky colour. */
        const val HAZE = 0.2f
        /**
         * The wooded slope at the foot of the cliffs along the New Jersey shore (Chris, 13 Dec: "there are
         * some trees on the waterfront as well"): its top is this share of the skyline's height above the
         * water (varying a little), at least SHORE_MIN_DEG; it is in the cliffs' shade, so its colours move
         * this far toward the cliff colour.
         */
        const val SHORE_SHARE = 0.35f
        const val SHORE_MIN_DEG = 0.35f
        const val SHORE_SHADE = 0.6f
        /** The slope's trees darken this much more toward the water (deeper in the cliffs' shade). */
        const val SHORE_FOOT_SHADE = 0.35f
        /** Snow on the talus at the cliffs' foot: a soft band this tall, this opaque at full snow. */
        const val SNOW_FOOT_EPX = 3f
        const val SNOW_FOOT_ALPHA = 0.22f
        /** The cliff face's columns: faint seams this far apart, this wide, this opaque. */
        const val SEAM_SPACING_EPX = 1.5f
        const val SEAM_EPX = 0.3f
        const val SEAM_LIGHT_ALPHA = 0.05f
        const val SEAM_DARK_ALPHA = 0.08f
        /** Ice slivers on the river at full ice, per 100 epx of tile width. */
        const val ICE_FLOES_PER_100EPX = 10
        /** Falling leaves at full: at most this many specks on the tile, this long. */
        const val FALLING_LEAVES_MAX = 4
        const val LEAF_EPX = 1.4f
        /** Seed for the fixed scatter of trees, snow, ice and leaves (the scene is the same each day). */
        const val SEED = 1883L
    }

    // ---- Phase 1: the app (PH1) --------------------------------------------------------------------

    /** PH1-02: when the tile changes. */
    object Live {
        /** The Sun dot moves on every quarter hour of the clock while it is up in the drawn window. */
        const val UPDATE_MINUTES = 15L
        /** The new day's picture is made this long after local midnight (the viewpoint's time zone). */
        const val AFTER_MIDNIGHT_S = 60L
        /** One extra update this long after the Sun goes behind the cliffs, for the set marker. */
        const val AFTER_BEHIND_S = 30L
    }

    /** PH1-01: what the launcher may ask for (LAUNCHER-HANDOFF.md). */
    object Launcher {
        const val AUTHORITY = "io.github.wotworth.palisades.tile"
        const val SETTINGS_ACTION = "io.github.wotworth.palisades.action.SETTINGS"
        val PACKAGES = setOf("io.github.wotworth.wplauncher", "io.github.wotworth.wplauncher.preview")
        /** wp-launcher's release certificate, SHA-256 (the value the Commute and Clock apps check). */
        const val CERT_SHA256_HEX = "a76a8518adf98b85d4972f180338ca8c3582c1470d7305800206899195a6741d"
        /** Picture sizes the provider accepts, pixels. */
        const val PICTURE_MIN_PX = 16
        const val PICTURE_MAX_PX = 2048
        /** wp-launcher's outside-tile action (its docs/external-tiles.md), and the tile's sizes there. */
        const val TILE_PROVIDER_ACTION = "io.github.wotworth.wplauncher.action.TILE_PROVIDER"
        const val SIZES = "medium,wide,large"
        /** Tile sizes the launcher has asked for, drawn ahead when the picture changes. */
        const val REMEMBERED_SIZES = 6
        /** Pictures kept in the cache for the current state (sizes, layers and glide frames), oldest removed first. */
        const val CACHE_FILES = 120
    }

    /** PH1-04: the settings page (the Commute app's Metro values). */
    object Page {
        const val EPX_PER_WIDTH = 360f
        const val BACKGROUND = 0xFF000000L
        const val TEXT_SECONDARY = 0x99FFFFFFL
        const val SIDE = 12f
        const val APP_TITLE_SIZE = 15f
        const val APP_TITLE_TOP = 12f
        const val TITLE_SIZE = 46f
        const val TITLE_GAP = 4f
        const val SECTION_SIZE = 24f
        const val SECTION_TOP = 24f
        const val SECTION_BOTTOM = 4f
        const val ITEM_SIZE = 20f
        const val ITEM_DETAIL_SIZE = 15f
        const val ITEM_MIN_HEIGHT = 40f
        const val ITEM_PAD = 6f
        const val BOTTOM = 40f
        const val TOGGLE_W = 44f
        const val TOGGLE_H = 20f
        const val TOGGLE_KNOB = 10f
        const val TOGGLE_STROKE = 2f
        /** The preview tile's gap above and below. */
        const val PREVIEW_GAP = 12f
        /** The settings page's preview and the chosen design's colour: the default green. */
        const val PREVIEW_ACCENT = 0xFF10893EL
    }

    /** The Windows Phone tilt on press (the Commute app's values). */
    object Motion {
        const val TILT_MAX_DEGREES = 17.2f
        const val TILT_MAX_SINK = 0.025f
        const val TILT_RELEASE_DELAY_MS = 200
        const val TILT_RELEASE_MS = 100
        const val TILT_CAMERA = 16f
    }
}
