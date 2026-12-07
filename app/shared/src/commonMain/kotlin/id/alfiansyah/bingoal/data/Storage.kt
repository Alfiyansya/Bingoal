package id.alfiansyah.bingoal.data

import id.alfiansyah.bingoal.Saved
import id.alfiansyah.bingoal.SavedStore
import id.alfiansyah.bingoal.protocolJson
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM

/** Keeps [Saved] in one JSON file inside the app's private [dir]. */
class Storage(dir: String) : SavedStore {
    private val file = dir.toPath() / "bingoal.json"
    private val draft = dir.toPath() / "bingoal.json.tmp"

    override fun load(): Saved = runCatching {
        protocolJson.decodeFromString<Saved>(FileSystem.SYSTEM.read(file) { readUtf8() })
    }.getOrDefault(Saved())

    override fun save(saved: Saved) {
        FileSystem.SYSTEM.write(draft) { writeUtf8(protocolJson.encodeToString(saved)) }
        FileSystem.SYSTEM.atomicMove(draft, file) // a crash mid-write never leaves half a file
    }
}
