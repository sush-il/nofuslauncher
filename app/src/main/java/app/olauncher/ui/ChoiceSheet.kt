package app.olauncher.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.TextView
import androidx.core.view.isVisible
import app.olauncher.R
import app.olauncher.databinding.DialogChoiceSheetBinding
import app.olauncher.helper.mainTypeface
import app.olauncher.helper.themeColor
import kotlin.math.ceil

/**
 * Pick one option from a short list. Replaces the small popup menus: big rows (or number chips when
 * [grid] is set), a tick on the chosen ones, slides up from the bottom and can be dragged down to close.
 */
class ChoiceSheet(
    private val activity: Activity,
    private val title: String,
    private val options: List<String>,
    private val checked: Set<Int> = emptySet(),
    private val grid: Boolean = false,
    private val onPick: (Int) -> Unit,
) : Dialog(activity) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val binding = DialogChoiceSheetBinding.inflate(LayoutInflater.from(context))
        setContentView(binding.root)

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(R.style.SheetAnimation)
            setDimAmount(0.55f)
        }
        binding.root.onProgress = { window?.setDimAmount(0.55f * (1f - it)) }
        binding.root.onDismiss = {
            window?.setWindowAnimations(0)
            dismiss()
        }
        binding.root.canDragDown = { !binding.choiceScroll.canScrollVertically(-1) }
        binding.choiceTitle.text = title

        val density = activity.resources.displayMetrics.density
        val maxHeight = (activity.resources.displayMetrics.heightPixels * 0.55f).toInt()
        fun pick(index: Int) {
            dismiss()
            onPick(index)
        }

        if (grid) {
            binding.choiceList.isVisible = false
            binding.choiceGrid.isVisible = true
            val rows = ceil(options.size / 3.0).toInt()
            options.forEachIndexed { index, label ->
                val selected = index in checked
                val chip = TextView(context).apply {
                    text = label
                    gravity = Gravity.CENTER
                    textSize = 20f
                    typeface = context.mainTypeface(bold = true)
                    setTextColor(context.themeColor(if (selected) R.attr.surfaceBase else R.attr.textOnSurface))
                    setBackgroundResource(if (selected) R.drawable.bg_choice_chip_selected else R.drawable.bg_choice_chip)
                    setOnClickListener { pick(index) }
                    layoutParams = GridLayout.LayoutParams(
                        GridLayout.spec(index / 3), GridLayout.spec(index % 3, 1f)
                    ).apply {
                        width = 0
                        height = (64 * density).toInt()
                        setMargins((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
                    }
                }
                binding.choiceGrid.addView(chip)
            }
            binding.choiceScroll.layoutParams.height = minOf((rows * 76 * density).toInt(), maxHeight)
        } else {
            options.forEachIndexed { index, label ->
                val row = LayoutInflater.from(context).inflate(R.layout.item_choice_row, binding.choiceList, false)
                val text = row.findViewById<TextView>(R.id.choiceLabel)
                text.text = label
                val selected = index in checked
                if (selected) text.typeface = Typeface.create(text.typeface, Typeface.BOLD)
                row.findViewById<View>(R.id.choiceCheck).isVisible = selected
                row.setOnClickListener { pick(index) }
                binding.choiceList.addView(row)
            }
            binding.choiceScroll.layoutParams.height = minOf((options.size * 56 * density).toInt(), maxHeight)
        }
    }
}
