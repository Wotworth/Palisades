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

    /** One keyframe of the natural sky: the Sun's elevation and the sky's colours then (see [Natural.SKY]). */
    class SkyKey(val el: Double, val top: Long, val mid: Long, val horizon: Long, val warm: Long, val warmth: Float)

    /**
     * Version 2, natural colours (Chris, 13 Dec: "more accurate colors, like blue for the sky and the
     * real color of the Palisades ... not cartoon-y"). Drawn pixel by pixel (ui/NaturalArt.kt) and lit
     * by where the Sun is: the cliffs face east, so they are sunlit in the morning and in their own
     * shade, backlit, through the afternoon.
     */
    /**
     * GFX-08, TER-07 (Chris, 20 Dec: "Keep the rock fall like this"): the rock fall of 12 May 2012 just south of
     * State Line Lookout, in version 2. Its place is from the 2014 USGS lidar (a treeless strip of boulders on the
     * slope at 245.8 to 247.6 degrees, 1.7 to 1.8 km away); its look from published descriptions (a pale scar on
     * the dark cliff, broken boulders below). The picture stretches heights 2x (HorizonCalendar.VERTICAL_EXAGGERATION),
     * so it is drawn 2x as wide as measured too: its true shape rather than its true width.
     */
    object RockFall {
        /** Its centre, degrees azimuth. */
        const val AZIMUTH = 246.7
        /** Half the scar's width on the face, metres (drawn). */
        const val SCAR_HALF_M = 30f
        /** Half the boulder cone's width at the cliff's foot and at its toe, metres (drawn). */
        const val CONE_TOP_M = 26f
        const val CONE_TOE_M = 55f
        /** The width of one broken column of rock, metres. */
        const val COLUMN_M = 5.5f
        /** The fresh rock's shades: buff, grey, iron-orange, darker buff. */
        val TONES = longArrayOf(0xFFD6BF99L, 0xFFC7B8A8L, 0xFFD1A378L, 0xFFB8A894L)
    }

    object Natural {
        /**
         * The sky by the Sun's elevation in degrees: high overhead, the middle heights, the horizon away
         * from the Sun, the horizon toward the Sun, and how strong that warm band is (0..1).
         */
        val SKY = listOf(
            SkyKey(-18.0, 0xFF050A18, 0xFF0A1429, 0xFF131E38, 0xFF131E38, 0f),
            SkyKey(-12.0, 0xFF0A152E, 0xFF122046, 0xFF26345C, 0xFF50405E, 0.5f),
            SkyKey(-6.0, 0xFF14264E, 0xFF30427A, 0xFF746E98, 0xFFCE7A5C, 0.9f),
            SkyKey(-3.0, 0xFF223F7A, 0xFF5C6CA6, 0xFFB896A6, 0xFFF48E4E, 1f),
            SkyKey(0.0, 0xFF2F5598, 0xFF7694C8, 0xFFD6C2C2, 0xFFFAAE60, 1f),
            SkyKey(3.0, 0xFF3463AA, 0xFF78A2D4, 0xFFCEDAE6, 0xFFFBCB88, 0.95f),
            SkyKey(6.0, 0xFF3368B0, 0xFF70A2D8, 0xFFC4D9EA, 0xFFFADCA6, 0.85f),
            SkyKey(12.0, 0xFF2E68B4, 0xFF639CD8, 0xFFBCD6EC, 0xFFF7E8C8, 0.6f),
            SkyKey(25.0, 0xFF2763B0, 0xFF5493D4, 0xFFB2D1EA, 0xFFF0EEE0, 0.4f),
            SkyKey(60.0, 0xFF225CA8, 0xFF4D8CCE, 0xFFACCDE8, 0xFFE8ECE8, 0.25f),
        )
        /** The horizon's colour fades into the middle one over this many degrees; the top colour is reached at SKY_TOP_DEG. */
        const val SKY_HORIZON_DEG = 5.5f
        const val SKY_TOP_DEG = 36f
        /** The warm band toward the Sun: its reach along the horizon and its height, in degrees; higher up it pales. */
        const val WARM_REACH_DEG = 36f
        const val WARM_HEIGHT_DEG = 7.5f
        /** After sunset the glow arches this much higher; a little of the warmth runs all along the horizon; the band's strength. */
        const val WARM_TWILIGHT_LIFT = 0.3f
        const val WARM_TWILIGHT_WIDEN = 0.9f
        const val WARM_ALL = 0.14f
        const val WARM_GAIN = 1.4f
        /** Higher up the warm band pales toward this light yellow. */
        const val WARM_PALE_COLOR = 0xFFFFF2CCL
        const val WARM_PALE = 0.75f
        const val WARM_PALE_DEG = 8f
        /** The glare around the Sun: its reach as a share of the tile width, and its strength. */
        const val SUN_GLOW_W = 0.42f
        const val SUN_GLOW = 0.85f
        /** The Sun high in the sky and near the horizon; its disc's bloom (radius in dot radii, alpha). */
        const val SUN_HIGH = 0xFFFFFCF0L
        const val SUN_LOW = 0xFFFFD27AL
        const val SUN_LOW_EL = 14.0
        const val SUN_BLOOM_RADIUS = 3.4f
        const val SUN_BLOOM_ALPHA = 0.6f
        /** The glare spilling over the ridge in front of the Sun: radius as a share of the tile width, alpha. */
        const val SPILL_W = 0.16f
        const val SPILL_ALPHA = 0.42f
        /** Night: the city's glow down the river to the south (the stars: [Stars]). */
        const val CITY_GLOW = 0xFFB87E5CL
        const val CITY_GLOW_AZ = 194.0
        const val CITY_GLOW_REACH_DEG = 22f
        const val CITY_GLOW_HEIGHT_DEG = 5f
        const val CITY_GLOW_ALPHA = 0.34f
        /** Fine grain: each pixel is rounded up or down at random, which hides the steps in smooth skies. */
        const val GRAIN = true
        /**
         * Each pixel of the land is the average of this many samples a side (3 = nine samples), and each pixel
         * of the river of this many, so that edges and details finer than a pixel come out soft instead of blocky.
         */
        const val SUPERSAMPLE = 3
        const val WATER_SAMPLES = 2
        /** A camera lens's slight softness: the share each pixel of the land and the river takes from each neighbour (0 = none). */
        const val LENS_SOFT = 0.1f

        /** Light: sunlight high and low, how much of it and of the sky's light a surface gets. */
        const val SUNLIGHT_HIGH = 0xFFFFF4E2L
        const val SUNLIGHT_LOW = 0xFFFFB26AL
        const val LOW_SUN_EL = 16.0
        const val DIRECT = 0.78f
        const val DIRECT_FULL_EL = 7.0
        const val AMBIENT = 0.43f
        const val AMBIENT_TINT = 0.5f
        const val NIGHT_FLOOR = 0.1f
        /** After sunset the land keeps some light until the Sun is this far down, fading over this many degrees; it turns this much bluer (0..0.5). */
        const val DUSK_END_EL = -12.0
        const val DUSK_SPAN_EL = 14.0
        const val DUSK_BLUE = 0.35f
        /**
         * LIT-01 (Chris, 31 Dec 2026): in the morning the sunlight comes down the cliffs from the top as the Sun
         * climbs over the hills behind the viewer (PalisadesTokens.Shade). Then, with the Sun behind the viewer,
         * its light reaches full strength between these elevations (in the afternoon DIRECT_FULL_EL holds, as before).
         */
        const val DIRECT_MORNING_FROM_EL = -2.0
        const val DIRECT_MORNING_FULL_EL = 3.0
        /**
         * ...and its colour at sunrise, deep pink-red (measured on Chris's photo: the lit rock is about 50% redder
         * than the shaded, hardly greener or bluer), turning to SUNLIGHT_LOW's by this elevation.
         */
        const val SUNLIGHT_SUNRISE = 0xFFFF6133L
        const val SUNLIGHT_SUNRISE_EL = 5.0
        /** The cliff face looks this way (degrees from north): east-south-east. */
        const val FACE_AZ = 110.0
        /** The Sun is "in the west" (in front of the viewer) from this azimuth, fully after this many degrees more. */
        const val WEST_FROM_AZ = 195.0
        const val WEST_SPAN_AZ = 35.0
        /** Distance haze toward the horizon's colour: least nearer than NEAR, most at FAR; a little more near the water. */
        const val HAZE_MIN = 0.12f
        const val HAZE_MAX = 0.62f
        const val HAZE_NEAR_M = 1500.0
        const val HAZE_FAR_M = 7000.0
        const val HAZE_LOW = 0.3f
        /** Sunlight scattered in the air in front of the cliffs, toward the Sun: strength and reach in degrees. */
        const val SCATTER = 0.3f
        const val SCATTER_REACH_DEG = 16f
        /** Backlight on the ridge's trees near the Sun: a bright rim, and light through the leaves. */
        const val RIM = 0.75f
        const val RIM_REACH_DEG = 10f
        const val TRANSMIT = 0.3f

        /**
         * The land is drawn at its true size, in metres, from the terrain file's distances. The Palisades'
         * rock: weathered diabase (warm grey) rusting in patches, pale where rock has fallen away lately,
         * dark where water seeps down it.
         */
        const val ROCK = 0xFF8C8074L
        const val ROCK_RUST = 0xFFA2714CL
        const val RUST = 0.6f
        const val ROCK_PALE = 0xFFB9AC96L
        const val ROCK_STAIN = 0.28f
        const val ROCK_TOP_LIGHT = 0.16f
        /** The face's ribs (columns in bundles) stand this far out, wander this far sideways as they climb; how dark the clefts between them. */
        const val RIB_DEPTH_M = 11f
        const val RIB_WANDER_M = 2.5f
        const val ROCK_SHADE = 0.42f
        /** Buttresses and the gullies between them: metres from one to the next, how far a buttress stands out; how far the woods cut through the rock in the gullies (0 never, 1 right to the top). */
        const val BUTTRESS_M = 120f
        const val BUTTRESS_DEPTH_M = 22f
        const val CLIFF_BREAKS = 0.7f
        /** Ledges on the rock face (brush, or snow in winter): how thick, how often, how strongly drawn; small trees on some. */
        const val LEDGE_M = 1.4f
        const val LEDGE_GATE = 0.46f
        const val LEDGE_ALPHA = 0.8f
        const val LEDGE_TREES = 0.35f
        /** Rock shows where the cliffs stand at least this high above the river; lower hills are all woods. */
        const val ROCK_FROM_M = 85f
        const val ROCK_FULL_M = 130f
        /** The wooded talus slope under the rock: its share of the height; open scree on it. */
        const val SLOPE_SHARE = 0.46f
        const val SCREE = 0.55f
        /** The woods: one tree to a plot this wide and this far up the slope from the next row; how tall the trees, give or take; the tallest. */
        const val TREE_CELL_W_M = 8f
        const val TREE_CELL_H_M = 4.5f
        const val TREE_M = 19f
        const val TREE_VARY_M = 6f
        const val TREE_MAX_M = 27f
        /** A crown's half-width as a share of the tree's height; half a trunk's width; the trunks' colour. */
        const val CROWN_WIDE = 0.27f
        const val TRUNK_M = 0.34f
        const val TRUNK = 0xFF3E352FL
        /** Bare trees: how much one crown of twigs hides, and how solid the woods behind the rim look through them. */
        const val TWIG_ALPHA = 0.33f
        const val BACK_WOODS = 0.62f
        /** Patches of woods this many metres across leaf out, turn and drop their leaves together. */
        const val PATCH_M = 140f
        /** Evergreens among the other trees: their share of the trees in a stand, their colour. */
        const val EVERGREEN_SHARE = 0.16f
        const val EVERGREEN_COLOR = 0xFF34493AL
        const val GROUND = 0xFF86694EL
        /** The rocky shore: this high above the water. */
        const val SHORE_M = 4f
        const val SHORE = 0xFF9A9288L
        const val LAND_MIN_DEG = 0.1f
        /** Land nearer than this (the viewer's own bank, at the edge of some views) is drawn as if it were this far off. */
        const val NEAR_LIMIT_M = 800.0
        /** The trees' true colours. */
        const val BARE = 0xFF78655FL
        const val SPRING_GREEN = 0xFF9DBA6AL
        const val SUMMER_GREEN = 0xFF4C7438L
        /** Snow: its colour, how much of it lies on the bare trees, the evergreens, the rock and the ground of the slope. */
        const val SNOW = 0xFFEEF3FCL
        const val SNOW_GAIN = 1.12f
        const val SNOW_ON_TREES = 0.26f
        const val SNOW_ON_EVERGREEN = 0.4f
        const val SNOW_ON_ROCK = 0.16f
        const val SNOW_ON_SLOPE = 0.92f

        /** The river: its own colour by day and at night, how much of it shows far and near, the cliffs' image in it. */
        const val WATER_BODY = 0xFF3E5C68L
        const val WATER_NIGHT = 0xFF060B16L
        const val WATER_FAR_BODY = 0.2f
        const val WATER_NEAR_BODY = 0.5f
        const val WATER_REFLECT = 0.8f
        const val WATER_SKY_LIFT = 3.5f
        const val WATER_LANES = 0.1f
        const val WATER_SHADOW = 0.12f
        /** The Sun's (or the afterglow's) light smeared down the ruffled water: strength, width at the far shore, widening. */
        const val WATER_GLOW = 0.55f
        const val STREAK_W0 = 3f
        const val STREAK_W = 0.55f
        const val REFLECT_LEN = 0.82f
        const val REFLECT_ALPHA = 0.8f
        /** The glitter path under the Sun: how wide at the far shore and how fast it widens, how dense, how bright. */
        const val GLITTER_SPREAD0 = 2.2f
        const val GLITTER_SPREAD = 0.5f
        const val GLITTER_DENSITY = 0.9f
        const val GLITTER_SHEEN = 0.25f
        const val ICE = 0xFFEEF3F8L
        /** The falling leaves in fall: how much lighter their upper side is than their lower. */
        const val LEAF_SHADE = 0.22f
        /** A soft darkening under the text line, for legibility: height in epx and strength at the bottom. */
        const val TEXT_SCRIM_EPX = 22f
        const val TEXT_SCRIM = 0.34f
        /** A soft dark edge under the white paths and marks, so they read on a bright sky: colour, extra width, alpha. */
        const val PATH_EDGE = 0xFF0A2548L
        const val PATH_EDGE_EPX = 1.0f
        const val PATH_EDGE_ALPHA = 0.07f
        /**
         * PH1-02 for version 2 (Chris, 13 Dec: every 15 minutes through the day, once for the night): the
         * picture stops changing once the Sun is this far below the horizon, which is SKY's first key. From
         * there until first light the tile shows one night picture.
         */
        const val NIGHT_EL = -18.0
        /** PH1-04, live updates off: version 2 shows the light of this many hours before solar noon (the cliffs lit, no Sun in view). */
        const val STILL_BEFORE_NOON_H = 2.5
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
    /**
     * SKY-01 (Chris, 22 Dec: "the stars represent the true constellations from this perspective"): the real
     * stars (Yale Bright Star Catalogue, assets/stars.csv, made by tools/stars/make_stars.py).
     */
    /**
     * LIT-01 (Chris, 31 Dec 2026, his photo of the cliffs lit from the top down just after sunrise): the shadow
     * of the hills behind the viewer on the Palisades (assets/shade.csv, made by tools/horizon/make_shade.py).
     */
    object Shade {
        const val ASSET = "shade.csv"
        /** The table's top row: the rim's trees, this many metres above the skyline point (make_shade.py --tree). */
        const val TREE_M = 20f
        /** The shadow's edge is soft over this many degrees of Sun elevation (the Sun's disc is about 0.53°). */
        const val EDGE_DEG = 0.5f
        /** Above this elevation the table isn't read: no spot it covers is shaded then. */
        const val MAX_EL = 16.0
    }

    object Stars {
        const val ASSET = "stars.csv"
        /**
         * The faintest star drawn in a fully dark sky. From the viewpoint's shore the eye sees to about magnitude 3;
         * 4.5 is darker than that, so the constellations' shapes read (Claude's default, 22 Dec; Chris can change it).
         */
        const val MAG_LIMIT = 4.5f
        /** The faintest star showing as the Sun sinks: at each Sun elevation (degrees), this magnitude; MAG_LIMIT below the last. */
        val TWILIGHT_SUN_EL = doubleArrayOf(-2.0, -6.0, -10.0, -14.0, -18.0)
        val TWILIGHT_MAG = floatArrayOf(-1.5f, 1.5f, 3.0f, 4.0f, MAG_LIMIT)
        /** A star fades in over this many magnitudes above the faintest showing. */
        const val FADE_MAG = 0.8f
        /** Brightness of the faintest star drawn, and of magnitude 0 and brighter (0..1, screened over the sky). */
        const val BRIGHT_FAINT = 0.4f
        const val BRIGHT_MAX = 1.0f
        /** Size (Gaussian radius, in pixels of the phone's screen) of the faintest star and of magnitude 0 and brighter. */
        const val SIZE_FAINT_PX = 0.75f
        const val SIZE_BRIGHT_PX = 1.9f
        /** Near the horizon, stars dim through more air: to 1/e at this elevation (degrees). */
        const val EXTINCTION_DEG = 3.5f
        /**
         * In a glide each picture shows the stars' trail since the picture before (as a long exposure does), so they
         * are seen to turn: the tail this bright compared with the head, each sample along the trail this bright (the
         * samples overlap, so a trail shows about a quarter as bright as its star), and one sample every this many pixels.
         */
        const val TRAIL_TAIL = 0.15f
        const val TRAIL_DENSITY = 0.1f
        const val TRAIL_STEP_PX = 0.6f
        const val TRAIL_SAMPLES_MAX = 240
    }

    object Animation {
        /**
         * SKY-01 (Chris, 22 Dec): at night the stars turn, so a glide through the night is no longer skipped: a
         * minute of full night counts as much as a minute of day, but all the night in a glide together counts as
         * no more than this many minutes of day, so hours of night don't crowd out dusk and dawn.
         */
        const val GLIDE_NIGHT_WEIGHT_MAX = 120.0
        /** A glide over more than this many hours eases in and out (starts gently, stops gently); a shorter one eases out. */
        const val GLIDE_EASE_INOUT_H = 1.0
        /**
         * ANI-01, version 2 (Chris, 21 Dec, smooth day to twilight to night): a glide's pictures are spread by how much
         * the light changes. Dawn and dusk (the Sun below this many degrees and above -18) count this many times as much
         * as the day; full night counts nothing. The way is measured in this many steps.
         */
        const val GLIDE_TWILIGHT_TOP_EL = 6.0
        const val GLIDE_TWILIGHT_WEIGHT = 3.0
        /** LIT-01: ...and the minutes the morning light comes down the cliffs (PalisadesTokens.Live.RISE_FROM_EL to _TO_EL) this many times. */
        const val GLIDE_RISE_WEIGHT = 8.0
        const val GLIDE_WEIGHT_STEPS = 600
        const val DURATION_MS = 1500L
        /** ANI-01: pictures the app draws for the glide (the last one is the new tile); the launcher plays them over DURATION_MS. */
        const val GLIDE_FRAMES = 20
        /**
         * ANI-01: a glide is one step of the Sun. The tile glides only from a picture at most this much older than
         * the new one (one and a half quarter hours). After a longer gap (the phone asleep, or Android holding the
         * app back) the picture just changes: one picture to draw instead of twenty, so catching up is quick.
         */
        const val GLIDE_MAX_GAP_S = 1350L

        /*
         * PH1-02, ANI-01 with launcher contract 4 (the tile changes only when it is seen; Chris, 20 Dec, 2a): the
         * glide runs from the picture last seen to now. A quarter hour away glides in DURATION_MS with GLIDE_FRAMES
         * pictures; longer away, longer and with more pictures, up to GLIDE_LONG_MS and GLIDE_FRAMES_MAX after
         * GLIDE_LONG_GAP_H hours or more (straight between). The launcher allows 200 to 5000 ms and 30 pictures.
         */
        const val GLIDE_LONG_MS = 5000L
        const val GLIDE_FRAMES_MAX = 30
        const val GLIDE_LONG_GAP_H = 4.0
        /**
         * Version 2's long glides: the cliffs and river are worked out at the glide's two ends and one more time
         * for each this many hours between (the light on them changes through dusk), at most LAND_KEYS_MAX times.
         */
        const val LAND_KEY_HOURS = 2.0
        const val LAND_KEYS_MAX = 5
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
        /**
         * LIT-01 (Chris, 31 Dec): in the morning, while the Sun is between these elevations, its light is coming
         * down the cliffs (the hills' shadow, PalisadesTokens.Shade, ends between about -0.5° and 3°): the picture
         * changes every RISE_UPDATE_MINUTES instead, and a glide through it moves the shadow's edge picture by picture.
         */
        const val RISE_UPDATE_MINUTES = 3L
        const val RISE_FROM_EL = -1.0
        const val RISE_TO_EL = 3.5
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
        /** Tile sizes the launcher has asked for are remembered; the newest of them are drawn ahead when the picture changes (one tile per app). */
        const val REMEMBERED_SIZES = 6
        const val PREDRAW_SIZES = 1
        /** Launcher contract 4: the pictures published last that a `seen` call may name as the one shown. */
        const val HISTORY = 8
        /** The scheduled work waits at most this long for a new state's pictures to be drawn. */
        const val SETTLE_SECONDS = 60L
        /** Pictures kept in the cache for the current state (sizes, layers and glide frames), oldest removed first. */
        const val CACHE_FILES = 120
        /** How hard the finished pictures are squeezed into their PNG files, 1 (quickest, biggest) to 9 (FastPng). */
        const val PNG_EFFORT = 1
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
        /** The preview's place while its first picture is being drawn. */
        const val PREVIEW_EMPTY = 0xFF1F1F1FL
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
