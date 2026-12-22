package io.github.wotworth.palisades

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import io.github.wotworth.palisades.PalisadesTokens.Launcher
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.dotRadius
import io.github.wotworth.palisades.ui.dotTrack
import java.io.FileNotFoundException
import java.time.Instant

/**
 * PH1-01: the tile's data for wp-launcher (docs/LAUNCHER-HANDOFF.md), the Commute and Clock apps'
 * pattern: read-only, and only for the launcher's packages signed with the launcher's release key.
 *
 * What wp-launcher uses (its docs/external-tiles.md, 11 Dec):
 * - `/info`: one row, [INFO_COLUMNS]: title, version, updated_at, next_update_at, sizes, label (0: the
 *   picture carries its own text line).
 * - `/tile?size=medium|wide|large&w=<px>&h=<px>`: the finished PNG: version 2 (natural colours) unless
 *   Chris chose version 1 in the settings, which is the default green.
 * - ANI-01, the glide (LAUNCHER-HANDOFF.md asks the launcher to play it): `/info` also gives
 *   glide_frames, glide_ms and glide_from (the version the glide starts from); `/tile?...&glide=<k>`
 *   (k = 1..glide_frames) is the k-th glide picture, the last one being the new tile.
 *
 * Also offered for a later launcher step (the ANI-01 glide, LAUNCHER-HANDOFF.md):
 * - `/state`: one row, [STATE_COLUMNS].
 * - `/picture?size=medium|wide|large&w=<px>&h=<px>&accent=<AARRGGBB hex>&layer=full|back|front|leaves`: PNG.
 * - `/dot?size=…`: the Sun dot's glide (ANI-01), rows [DOT_COLUMNS], in tile epx; empty without a dot.
 * - `call("refresh")`: Start is showing; brings the state up to date. Returns `version`.
 * - Launcher contract 4 (its docs/tile-contract.md section 5b; Chris, 20 Dec): `/info` has `on_view` = 1, and the
 *   launcher calls `call("seen")` with `shown`, `size`, `w`, `h` when the tile comes on screen and at each
 *   `next_update_at` while it stays there. The tile changes only then, gliding from the picture last seen.
 * - `notifyChange` on `content://io.github.wotworth.palisades.tile` whenever the picture changes.
 */
open class TileProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    protected open fun caller(): String? = callingPackage

    protected open fun hasCertificate(pkg: String, sha256: ByteArray): Boolean =
        context!!.packageManager.hasSigningCertificate(pkg, sha256, PackageManager.CERT_INPUT_SHA256)

    protected open fun engine(): TileEngine = context!!.engine

    private fun check() {
        val c = caller()
        // The app itself (its settings page and tests) may read it too.
        if (c == context?.packageName) return
        if (c !in Launcher.PACKAGES) throw SecurityException("PH1-01: the Palisades tile is only for wp-launcher, not $c")
        if (!runCatching { hasCertificate(c!!, CERT) }.getOrDefault(false)) {
            throw SecurityException("PH1-01: $c isn't signed with wp-launcher's release key")
        }
    }

    /**
     * The state the launcher is shown. If the time has moved past it, the new one is being drawn: the
     * launcher is told when it is ready (its rule: draw first, then raise the version, then notify).
     */
    private fun current(): TileState = engine().peek()

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        check()
        val cursor = when (uri.path) {
            "/info" -> infoRow(current())
            "/state" -> stateRow(current())
            "/dot" -> dotRows(current(), size(uri))
            else -> return null
        }
        return cursor.also { it.setNotificationUri(context!!.contentResolver, TileEngine.URI) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        check()
        if (mode != "r") throw FileNotFoundException("read-only")
        if (uri.path == "/tile") {
            // The launcher's request: the finished picture at exactly w x h, cached per state and size.
            val l = Launcher
            val w = uri.getQueryParameter("w")?.toIntOrNull()?.takeIf { it in l.PICTURE_MIN_PX..l.PICTURE_MAX_PX } ?: throw FileNotFoundException("w missing")
            val h = uri.getQueryParameter("h")?.toIntOrNull()?.takeIf { it in l.PICTURE_MIN_PX..l.PICTURE_MAX_PX } ?: throw FileNotFoundException("h missing")
            val tile = size(uri)
            engine().remember(tile, w, h)
            val state = current()
            uri.getQueryParameter("glide")?.let { g ->
                val k = g.toIntOrNull() ?: throw FileNotFoundException("glide")
                val frames = engine().glide(state, tile, w, h, PalisadesTokens.Colors.ACCENT)
                val file = frames.getOrNull(k - 1) ?: throw FileNotFoundException("no glide picture $k")
                return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            val file = engine().picture(state, tile, w, h, PalisadesTokens.Colors.ACCENT, Layer.FULL)
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
        if (uri.path != "/picture") throw FileNotFoundException("no such file")
        val w = uri.getQueryParameter("w")?.toIntOrNull() ?: throw FileNotFoundException("w missing")
        val h = uri.getQueryParameter("h")?.toIntOrNull() ?: throw FileNotFoundException("h missing")
        val accent = uri.getQueryParameter("accent")?.let { runCatching { java.lang.Long.parseLong(it.removePrefix("#"), 16) }.getOrNull() }
            ?.let { if (it <= 0xFFFFFF) it or 0xFF000000L else it } ?: PalisadesTokens.Colors.ACCENT
        val layer = uri.getQueryParameter("layer")?.let { l -> Layer.entries.firstOrNull { it.name.equals(l, ignoreCase = true) } } ?: Layer.FULL
        val file = engine().picture(current(), size(uri), w, h, accent, layer)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        check()
        return when (method) {
            "refresh" -> Bundle().apply { putLong("version", engine().update().version) }
            "seen" -> {
                val e = extras ?: Bundle()
                val l = Launcher
                val tile = sizeOf(e.getString("size"))
                val w = e.getInt("w").takeIf { it in l.PICTURE_MIN_PX..l.PICTURE_MAX_PX }
                val h = e.getInt("h").takeIf { it in l.PICTURE_MIN_PX..l.PICTURE_MAX_PX }
                val shown = e.getLong("shown")
                // Without the tile's pixels there is nothing to draw at: the picture shown stays.
                Bundle().apply { putLong("version", if (w == null || h == null) shown else engine().seen(shown, tile, w, h)) }
            }
            else -> null
        }
    }

    /** The tile layout for `size`; a small tile (not offered) gets the medium layout scaled down. */
    private fun size(uri: Uri): TileSize = sizeOf(uri.getQueryParameter("size"))

    private fun sizeOf(s: String?): TileSize = when (s) {
        "small" -> TileSize.MEDIUM
        else -> TileSize.entries.firstOrNull { it.label == s } ?: TileSize.WIDE
    }

    private fun infoRow(s: TileState): Cursor {
        val day = engine().days(s.date)[0]
        // When this picture next changes. Contract 4: the launcher calls `seen` then, if the tile is on screen.
        val e = engine()
        val next = if (e.onView) TileModel.nextUpdate(e.now(), e.days(TileModel.dateAt(e.now()))[0], s.settings)
            else TileModel.nextUpdate(Instant.ofEpochMilli(s.updatedAt), day, s.settings, quarterAtNight = false)
        return MatrixCursor(INFO_COLUMNS).apply {
            // Frames exist only if the Sun has a track to move along and, for version 2, is in the picture,
            // which depends on the tile's size: the one on Start is the size asked for last.
            val frames = engine().glideFrames(s, engine().lastAsked()?.first ?: TileSize.WIDE)
            addRow(arrayOf<Any?>(context!!.getString(R.string.app_name), s.version, s.updatedAt, next.toEpochMilli(), Launcher.SIZES, 0,
                frames, if (frames > 0) engine().glideMs(s) else 0L, if (frames > 0) s.glideFromVersion else 0L, 1))
        }
    }

    private fun stateRow(s: TileState): Cursor {
        val (day) = engine().days(s.date)
        val tz = TileModel.zone
        return MatrixCursor(STATE_COLUMNS).apply {
            addRow(arrayOf<Any?>(
                s.version, s.updatedAt, s.dotAt, s.glideFrom,
                day.behindCliffs.toEpochMilli(), day.sunset.toEpochMilli(), tz.id,
                dotRadius(TileSize.WIDE), dotRadius(TileSize.LARGE), PalisadesTokens.Colors.SUN,
                PalisadesTokens.Animation.DURATION_MS, PalisadesTokens.Animation.LEAF_DRIFT_EPX,
                PalisadesTokens.Tile.MEDIUM, PalisadesTokens.Tile.WIDE, PalisadesTokens.Tile.LARGE,
                PalisadesTokens.Light.HALO_RADIUS, PalisadesTokens.Light.HALO_ALPHA,
            ))
        }
    }

    private fun dotRows(s: TileState, tile: TileSize): Cursor {
        val c = MatrixCursor(DOT_COLUMNS)
        val to = s.dotAt ?: return c
        val scene = engine().scene(s, PalisadesTokens.Colors.ACCENT)
        dotTrack(scene, s.settings.look(), tile, s.glideFrom?.let { Instant.ofEpochMilli(it) }, Instant.ofEpochMilli(to))
            .forEach { c.addRow(arrayOf<Any?>(it.t.toEpochMilli(), it.x, it.y)) }
        return c
    }

    override fun getType(uri: Uri): String? = if (uri.path == "/picture" || uri.path == "/tile") "image/png" else null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = throw UnsupportedOperationException("read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = throw UnsupportedOperationException("read-only")

    companion object {
        val CERT: ByteArray = Launcher.CERT_SHA256_HEX.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        val STATE_COLUMNS = arrayOf(
            "version", "updated_at", "dot_at", "glide_from", "behind_at", "sunset_at", "time_zone",
            "dot_radius_epx", "dot_radius_large_epx", "dot_color", "glide_ms", "leaf_drift_epx",
            "medium_epx", "wide_epx", "large_epx", "halo_radius", "halo_alpha",
        )
        val DOT_COLUMNS = arrayOf("t", "x_epx", "y_epx")
        val INFO_COLUMNS = arrayOf("title", "version", "updated_at", "next_update_at", "sizes", "label", "glide_frames", "glide_ms", "glide_from", "on_view")
    }
}
