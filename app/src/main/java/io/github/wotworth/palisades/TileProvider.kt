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
 * - `/state`: one row, [STATE_COLUMNS].
 * - `/picture?size=medium|wide|large&w=<px>&h=<px>&accent=<AARRGGBB hex>&layer=full|back|front|leaves`: PNG.
 * - `/dot?size=…`: the Sun dot's glide (ANI-01), rows [DOT_COLUMNS], in tile epx; empty without a dot.
 * - `call("refresh")`: Start is showing; brings the state up to date. Returns `version`.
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

    /** The state now; if it moved on, the launcher is told (it then reads again and finds no change). */
    private fun current(): TileState {
        val (s, changed) = engine().state()
        if (changed) engine().notifyLauncher()
        return s
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        check()
        val cursor = when (uri.path) {
            "/state" -> stateRow(current())
            "/dot" -> dotRows(current(), size(uri))
            else -> return null
        }
        return cursor.also { it.setNotificationUri(context!!.contentResolver, TileEngine.URI) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        check()
        if (uri.path != "/picture" || mode != "r") throw FileNotFoundException("no such file")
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
            else -> null
        }
    }

    private fun size(uri: Uri): TileSize = uri.getQueryParameter("size")?.let { s -> TileSize.entries.firstOrNull { it.label == s } } ?: TileSize.WIDE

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

    override fun getType(uri: Uri): String? = if (uri.path == "/picture") "image/png" else null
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
    }
}
