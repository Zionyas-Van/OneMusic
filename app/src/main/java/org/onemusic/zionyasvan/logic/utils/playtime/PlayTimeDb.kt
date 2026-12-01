package org.onemusic.zionyasvan.logic.utils.playtime

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

/**
 * 听歌时长本地库。
 * 存放位置：getExternalFilesDir(null)/onemusic/playtime.db
 * 应用私有外部目录，无需任何存储权限，Android 11+ 的 Scoped Storage 下同样可写。
 * 主键：音乐名 + 作者名 + 专辑名（三者拼接后 UNIQUE），重复命中直接累加。
 */
class PlayTimeDb private constructor(context: Context) :
    SQLiteOpenHelper(context, dbFile(context).absolutePath, null, VERSION) {

    companion object {
        private const val VERSION = 1
        private const val DIR_NAME = "onemusic"
        private const val DB_NAME = "playtime.db"
        private const val SEP = "\u0001"

        @Volatile
        private var instance: PlayTimeDb? = null

        /** 数据目录：外部私有目录优先，取不到时退回内部私有目录（保证永远有地方写）。 */
        fun dataDir(context: Context): File {
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            val dir = File(base, DIR_NAME)
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        private fun dbFile(context: Context) = File(dataDir(context), DB_NAME)

        fun get(context: Context): PlayTimeDb =
            instance ?: synchronized(this) {
                instance ?: PlayTimeDb(context.applicationContext).also { instance = it }
            }

        fun makeKey(title: String?, artist: String?, album: String?): String =
            listOf(title ?: "", artist ?: "", album ?: "").joinToString(SEP)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS playtime(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ukey TEXT NOT NULL UNIQUE," +
                "title TEXT," +
                "artist TEXT," +
                "album TEXT," +
                "ms INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_artist ON playtime(artist)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_album ON playtime(album)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 目前只有 v1，将来加字段在这里迁移
    }

    /** 累加一首歌的时长（毫秒）。命中同一 歌名+歌手+专辑 就累加，否则新建。 */
    fun add(title: String?, artist: String?, album: String?, deltaMs: Long) {
        if (deltaMs <= 0) return
        val key = makeKey(title, artist, album)
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                "INSERT INTO playtime(ukey,title,artist,album,ms) VALUES(?,?,?,?,?) " +
                    "ON CONFLICT(ukey) DO UPDATE SET ms = ms + excluded.ms",
                arrayOf<Any>(key, title ?: "", artist ?: "", album ?: "", deltaMs)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun msFor(title: String?, artist: String?, album: String?): Long =
        queryLong(
            "SELECT ms FROM playtime WHERE ukey = ?",
            arrayOf(makeKey(title, artist, album))
        )

    fun msForAlbum(album: String?): Long =
        queryLong("SELECT SUM(ms) FROM playtime WHERE album = ?", arrayOf(album ?: ""))

    fun msForArtist(artist: String?): Long =
        queryLong("SELECT SUM(ms) FROM playtime WHERE artist = ?", arrayOf(artist ?: ""))

    fun totalMs(): Long = queryLong("SELECT SUM(ms) FROM playtime", emptyArray())

    private fun queryLong(sql: String, args: Array<Any>): Long {
        readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }
}
