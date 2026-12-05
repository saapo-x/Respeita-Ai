package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LinkedSchool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studentPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voz_segura_student_prefs"
)

class StudentPreferences(private val context: Context) {

    private fun schoolIdKey(uid: String) = stringPreferencesKey("linked_school_id_$uid")
    private fun schoolNameKey(uid: String) = stringPreferencesKey("linked_school_name_$uid")
    private fun schoolCodeKey(uid: String) = stringPreferencesKey("linked_school_code_$uid")

    fun observeLinkedSchool(uid: String): Flow<LinkedSchool?> =
        context.studentPrefsDataStore.data.map { prefs ->
            val id = prefs[schoolIdKey(uid)]
            val name = prefs[schoolNameKey(uid)]
            val code = prefs[schoolCodeKey(uid)]
            if (!id.isNullOrBlank() && !name.isNullOrBlank() && !code.isNullOrBlank()) {
                LinkedSchool(schoolId = id, schoolName = name, accessCode = code)
            } else {
                null
            }
        }

    suspend fun saveLinkedSchool(uid: String, school: LinkedSchool) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[schoolIdKey(uid)] = school.schoolId
            prefs[schoolNameKey(uid)] = school.schoolName
            prefs[schoolCodeKey(uid)] = school.accessCode
        }
    }

    suspend fun clearLinkedSchool(uid: String) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs.remove(schoolIdKey(uid))
            prefs.remove(schoolNameKey(uid))
            prefs.remove(schoolCodeKey(uid))
        }
    }
}
