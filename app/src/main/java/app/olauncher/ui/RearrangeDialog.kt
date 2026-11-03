package app.olauncher.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogRearrangeBinding

/**
 * Reorder the home screen apps: drag a row by its handle. The new order is saved when the sheet closes.
 */
class RearrangeDialog(
    private val activity: Activity,
    private val prefs: Prefs,
    private val onClosed: () -> Unit,
) : Dialog(activity) {

    private val items = prefs.readHomeSlots().toMutableList()
    private lateinit var touchHelper: ItemTouchHelper

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val binding = DialogRearrangeBinding.inflate(LayoutInflater.from(context))
        setContentView(binding.root)

        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(R.style.SheetAnimation)
            setDimAmount(0.55f)
        }

        binding.rearrangeEmpty.isVisible = items.isEmpty()
        binding.rearrangeDone.setOnClickListener { dismiss() }

        val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = items.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = object : RecyclerView.ViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_rearrange_app, parent, false)
            ) {}

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                holder.itemView.findViewById<TextView>(R.id.rowName).text = items[position].name
                // Touching the handle starts the drag straight away
                holder.itemView.findViewById<ImageView>(R.id.dragHandle).setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(holder)
                    false
                }
            }
        }
        touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun isLongPressDragEnabled() = false

            override fun onMove(rv: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
                val a = from.bindingAdapterPosition
                val b = to.bindingAdapterPosition
                items.add(b, items.removeAt(a))
                adapter.notifyItemMoved(a, b)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                viewHolder?.itemView?.alpha = if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) 0.75f else 1f
            }

            override fun clearView(rv: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(rv, viewHolder)
                viewHolder.itemView.alpha = 1f
            }
        })
        binding.rearrangeList.layoutManager = LinearLayoutManager(context)
        binding.rearrangeList.adapter = adapter
        touchHelper.attachToRecyclerView(binding.rearrangeList)

        // Up to about half the screen, then it scrolls
        val density = activity.resources.displayMetrics.density
        val maxHeight = (activity.resources.displayMetrics.heightPixels * 0.5f - 90 * density).toInt()
        binding.rearrangeList.layoutParams.height = minOf((items.size * 56 * density).toInt(), maxHeight).coerceAtLeast(0)

        setOnDismissListener {
            if (items.isNotEmpty()) prefs.writeHomeSlots(items)
            onClosed()
        }
    }
}
