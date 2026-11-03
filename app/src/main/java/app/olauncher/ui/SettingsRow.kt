package app.olauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.res.use
import app.olauncher.R

/**
 * One reusable settings row: icon bubble, title, subtitle, and either a chevron or a switch.
 * Declare it in XML with app:rowIcon / rowTitle / rowSubtitle / rowHasSwitch.
 */
class SettingsRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val icon: ImageView
    private val title: TextView
    private val subtitle: TextView
    private val chevron: ImageView
    private val switch: SwitchCompat

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = (16 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
        isClickable = true
        isFocusable = true
        LayoutInflater.from(context).inflate(R.layout.view_settings_row, this, true)
        icon = findViewById(R.id.rowIcon)
        title = findViewById(R.id.rowTitle)
        subtitle = findViewById(R.id.rowSubtitle)
        chevron = findViewById(R.id.rowChevron)
        switch = findViewById(R.id.rowSwitch)

        context.obtainStyledAttributes(attrs, R.styleable.SettingsRow).use { a ->
            a.getResourceId(R.styleable.SettingsRow_rowIcon, 0).takeIf { it != 0 }?.let(icon::setImageResource)
            title.text = a.getString(R.styleable.SettingsRow_rowTitle)
            setSubtitle(a.getString(R.styleable.SettingsRow_rowSubtitle))
            setHasSwitch(a.getBoolean(R.styleable.SettingsRow_rowHasSwitch, false))
        }
    }

    /** Replace the chevron/switch with your own view (e.g. color circles). */
    fun setTrailing(view: View) {
        chevron.visibility = View.GONE
        switch.visibility = View.GONE
        (findViewById<android.widget.FrameLayout>(R.id.rowTrailing)).addView(view)
    }

    fun setTitleTypeface(typeface: android.graphics.Typeface?) {
        title.typeface = typeface
    }

    /** Bold, uppercase title with no subtitle: used for action lists. */
    fun asAction(label: String) {
        // Tighter rows so a sheet of actions stays short
        val d = resources.displayMetrics.density
        setPadding((16 * d).toInt(), (7 * d).toInt(), (16 * d).toInt(), (7 * d).toInt())
        findViewById<View>(R.id.rowIcon).parent.let { (it as View).layoutParams.apply { width = (38 * d).toInt(); height = (38 * d).toInt() } }
        title.textSize = 14f
        title.text = label.uppercase()
        title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
        setSubtitle(null)
    }

    /** An information row: no chevron, no click feedback. */
    fun makeStatic() {
        chevron.visibility = View.GONE
        isClickable = false
        isFocusable = false
    }

    /** Grey the row out and ignore taps, e.g. when another setting has taken over its job. */
    fun setRowEnabled(enabled: Boolean) {
        alpha = if (enabled) 1f else 0.4f
        isClickable = enabled
        switch.isEnabled = enabled
    }

    fun setTitle(text: CharSequence?) {
        title.text = text
    }

    fun setIcon(@androidx.annotation.DrawableRes resId: Int) = icon.setImageResource(resId)

    fun setSubtitle(text: CharSequence?) {
        subtitle.text = text
        subtitle.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    fun setHasSwitch(has: Boolean) {
        switch.visibility = if (has) View.VISIBLE else View.GONE
        chevron.visibility = if (has) View.GONE else View.VISIBLE
        // The whole row toggles the switch, not just the small control.
        if (has) setOnClickListener { switch.toggle() }
    }

    var isChecked: Boolean
        get() = switch.isChecked
        set(value) { switch.isChecked = value }

    private var checkedListener: ((Boolean) -> Unit)? = null

    fun setOnCheckedChangeListener(listener: (Boolean) -> Unit) {
        checkedListener = listener
        switch.setOnCheckedChangeListener { _, checked -> listener(checked) }
    }

    /** Update the switch without firing the listener, e.g. to show state or undo a refused toggle. */
    fun setCheckedSilently(checked: Boolean) {
        switch.setOnCheckedChangeListener(null)
        switch.isChecked = checked
        checkedListener?.let { l -> switch.setOnCheckedChangeListener { _, c -> l(c) } }
    }
}
