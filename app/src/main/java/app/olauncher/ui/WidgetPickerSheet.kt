package app.olauncher.ui

import android.app.Activity
import android.app.Dialog
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.olauncher.R
import app.olauncher.databinding.DialogChoiceSheetBinding
import app.olauncher.helper.mainTypeface
import app.olauncher.helper.themeColor

/**
 * Pick a widget in two steps: first the app (with how many widgets it has), then one of that app's widgets,
 * shown with its preview picture and size. [sizeLabel] turns a provider into text like "3 x 2".
 */
class WidgetPickerSheet(
    private val activity: Activity,
    private val title: String,
    private val providers: List<AppWidgetProviderInfo>,
    private val sizeLabel: (AppWidgetProviderInfo) -> String,
    private val onPick: (AppWidgetProviderInfo) -> Unit,
) : Dialog(activity) {

    private val pm = activity.packageManager
    private val density = activity.resources.displayMetrics.density
    private lateinit var binding: DialogChoiceSheetBinding

    private fun appLabel(pkg: String) = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun dp(v: Int) = (v * density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogChoiceSheetBinding.inflate(LayoutInflater.from(context))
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
        // Fixed height so the sheet does not jump between the two steps
        binding.choiceScroll.layoutParams.height = (activity.resources.displayMetrics.heightPixels * 0.62f).toInt()
        showApps()
    }

    private fun showApps() {
        binding.choiceTitle.text = title
        binding.choiceList.removeAllViews()
        providers.groupBy { it.provider.packageName }
            .map { (pkg, list) -> Triple(pkg, appLabel(pkg), list) }
            .sortedBy { it.second.lowercase() }
            .forEach { (pkg, label, list) ->
                val icon = try { pm.getApplicationIcon(pkg) } catch (e: Exception) { null }
                binding.choiceList.addView(row(icon, label, list.size.toString()) { showWidgets(label, list) })
            }
        binding.choiceScroll.scrollTo(0, 0)
    }

    private fun showWidgets(appName: String, list: List<AppWidgetProviderInfo>) {
        binding.choiceTitle.text = appName
        binding.choiceList.removeAllViews()
        binding.choiceList.addView(row(null, activity.getString(R.string.widgets_all_apps), null, back = true) { showApps() })
        list.sortedBy { it.loadLabel(pm).lowercase() }.forEach { info ->
            binding.choiceList.addView(widgetRow(info))
        }
        binding.choiceScroll.scrollTo(0, 0)
    }

    private fun row(icon: android.graphics.drawable.Drawable?, label: String, trailing: String?, back: Boolean = false, click: () -> Unit): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), 0, dp(24), 0)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
            val attr = intArrayOf(android.R.attr.selectableItemBackground)
            context.obtainStyledAttributes(attr).also { background = it.getDrawable(0) }.recycle()
            setOnClickListener { click() }
        }
        if (back) {
            row.addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_arrow_back)
                setColorFilter(context.themeColor(R.attr.textOnSurface))
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(16) }
            })
        } else if (icon != null) {
            row.addView(ImageView(context).apply {
                setImageDrawable(icon)
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(16) }
            })
        }
        row.addView(TextView(context).apply {
            text = label
            textSize = 17f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = context.mainTypeface(bold = false)
            setTextColor(context.themeColor(R.attr.textOnSurface))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (trailing != null) row.addView(TextView(context).apply {
            text = trailing
            textSize = 15f
            typeface = context.mainTypeface(bold = false)
            setTextColor(context.themeColor(R.attr.textOnSurfaceMuted))
        })
        return row
    }

    private fun widgetRow(info: AppWidgetProviderInfo): View {
        // The widget's own preview picture if it has one; otherwise a compact row with its icon
        val preview = try { info.loadPreviewImage(context, 0) } catch (e: Exception) { null }
        val layoutPreview = if (preview == null) inflatePreviewLayout(info) else null
        val hasPreview = preview != null || layoutPreview != null
        val card = LinearLayout(context).apply {
            orientation = if (hasPreview) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(dp(20), dp(5), dp(20), dp(5)) }
            setBackgroundResource(R.drawable.bg_settings_card)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener {
                dismiss()
                onPick(info)
            }
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = if (hasPreview) LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            else LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            if (hasPreview) setPadding(0, dp(8), 0, 0)
        }
        val gravity = if (hasPreview) Gravity.CENTER else Gravity.START
        texts.addView(TextView(context).apply {
            text = info.loadLabel(pm)
            textSize = 16f
            typeface = context.mainTypeface(bold = true)
            this.gravity = gravity
            setTextColor(context.themeColor(R.attr.textOnSurface))
        })
        texts.addView(TextView(context).apply {
            text = sizeLabel(info)
            textSize = 13f
            typeface = context.mainTypeface(bold = false)
            this.gravity = gravity
            setTextColor(context.themeColor(R.attr.textOnSurfaceMuted))
        })
        if (layoutPreview != null) {
            card.addView(layoutPreview)
            card.addView(texts)
        } else if (preview != null) {
            card.addView(ImageView(context).apply {
                setImageDrawable(preview)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110))
            })
            card.addView(texts)
        } else {
            card.addView(ImageView(context).apply {
                setImageDrawable(info.loadIcon(context, 0))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(16) }
            })
            card.addView(texts)
        }
        return card
    }

    /**
     * Newer widgets ship a preview layout instead of a picture. Inflate it from the widget's own app, lay it
     * out at the widget's minimum size and scale it down to fit the card. Null if the widget has none or it fails.
     */
    @android.annotation.SuppressLint("ResourceType") // previewLayout is a layout id, lint just cannot tell
    private fun inflatePreviewLayout(info: AppWidgetProviderInfo): View? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || info.previewLayout == 0) return null
        return try {
            val appContext = context.createPackageContext(info.provider.packageName, 0)
            val view = LayoutInflater.from(appContext).inflate(info.previewLayout, null, false)
            val w = dp(maxOf(info.minWidth, 110))
            val h = dp(maxOf(info.minHeight, 110))
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val box = dp(110)
            val scale = minOf(box.toFloat() / w, box.toFloat() / h, 1f)
            // Draw the laid-out view into a bitmap so it scales like a picture
            val bitmap = android.graphics.Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.scale(scale, scale)
            view.draw(canvas)
            ImageView(context).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, box)
            }
        } catch (e: Throwable) {
            null
        }
    }
}
