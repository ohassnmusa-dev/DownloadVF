package com.osama.downloadvf.data

/** Serializes engine updates, metadata extraction, and downloads so the binary is never replaced mid-process. */
object YoutubeDLOperationLock {
    val monitor = Any()
}
