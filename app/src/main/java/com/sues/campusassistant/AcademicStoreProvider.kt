package com.sues.campusassistant

import android.content.Context
import com.sues.campusassistant.data.AcademicStore
import com.sues.campusassistant.model.AcademicSnapshot

object AcademicStoreProvider {
    fun read(context: Context): AcademicSnapshot? = AcademicStore(context).read()
}
