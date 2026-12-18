package com.acxelinlabs.hisaabsaathi.data

import android.content.Context
import com.acxelinlabs.hisaabsaathi.core.People
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Who uses the app on this phone (names, languages, whether a face is kept) and who is using it
 * now. Encrypted on the phone with the details' key; never uploaded, never part of "Help improve".
 * Before anyone is added, this is just person 0: the app works exactly as it did.
 */
class PeopleStore(context: Context) {
    private val file = File(context.filesDir, "people.enc")
    private val crypt = ProfileStore(context)
    private val _flow = MutableStateFlow(People())
    val flow: StateFlow<People> = _flow

    suspend fun load(): People = withContext(Dispatchers.IO) {
        val read = runCatching { crypt.decrypt(file)?.let { People.decode(String(it, Charsets.UTF_8)) } }.getOrNull()
        if (read != null && _flow.value.persons.isEmpty()) _flow.value = read
        _flow.value
    }

    suspend fun save(p: People) {
        _flow.value = p
        withContext(Dispatchers.IO) { runCatching { crypt.encrypt(file, p.encode().toByteArray(Charsets.UTF_8)) } }
    }

    suspend fun clear() {
        _flow.value = People()
        withContext(Dispatchers.IO) { file.delete() }
    }
}
