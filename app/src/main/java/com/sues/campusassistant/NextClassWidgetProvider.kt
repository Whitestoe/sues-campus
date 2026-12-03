package com.sues.campusassistant

import android.content.Context
import com.sues.campusassistant.widget.CampusAppWidgets
import com.sues.campusassistant.widget.CampusWidgetProvider
import com.sues.campusassistant.widget.WidgetKind

class NextClassWidgetProvider : CampusWidgetProvider() {
    override val defaultKind = WidgetKind.NEXT_CLASS

    companion object {
        fun updateAll(context: Context) = CampusAppWidgets.updateAll(context)
    }
}
