package app.olauncher.ui

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.transition.TransitionManager
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.helper.themeColor

/**
 * Makes a settings section collapsible: tapping its [header] shows or hides its [group] of rows, with an arrow
 * on the header. Whether a section is open is remembered, so the page opens the way you left it.
 */
object SettingsSections {

    fun bind(header: TextView, group: View, prefs: Prefs, key: String) {
        fun show(open: Boolean) {
            group.visibility = if (open) View.VISIBLE else View.GONE
            val icon = ContextCompat.getDrawable(header.context, if (open) R.drawable.ic_chevron_down else R.drawable.ic_chevron_right)!!.mutate()
            header.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, icon, null)
            TextViewCompat.setCompoundDrawableTintList(header, android.content.res.ColorStateList.valueOf(header.context.themeColor(R.attr.textSectionHeader)))
        }
        show(prefs.isSectionOpen(key))
        header.setOnClickListener {
            val open = group.visibility != View.VISIBLE
            prefs.setSectionOpen(key, open)
            // Animate the rows below sliding up or down
            (group.parent as? ViewGroup)?.let { TransitionManager.beginDelayedTransition(it) }
            show(open)
        }
    }
}
