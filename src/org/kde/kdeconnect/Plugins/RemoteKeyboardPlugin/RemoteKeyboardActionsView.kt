package org.kde.kdeconnect.Plugins.RemoteKeyboardPlugin

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.view.children
import org.kde.kdeconnect_tp.R
import kotlin.math.roundToInt

/**
 * A view that shows available actions of the remote keyboard. It takes care of laying out the
 * children in a row with two properties:
 * 1. Supports fixed child size; all children are aligned to the bottom of the view. Using
 * LinearLayout will stretch the children horizontally if using weights to distribute views.
 * 2. Equal free space distribution (if needed, this can be customized or even dynamically set
 * via some properties in the future; e.g. it may look a bit odd on larger screens)
 */
class RemoteKeyboardActionsView : LinearLayoutCompat {

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet, defStyle: Int) : super(context, attrs, defStyle)

    // Layout the children in a row with equally distributed space
    // The children are aligned to the bottom
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val contentWidth = right - left - paddingLeft - paddingRight
        val contentBottom = bottom - paddingBottom
        val spacing = contentWidth / (childCount + 1).toFloat()
        children.forEachIndexed { index, view ->
            val center = paddingLeft + (index + 1) * spacing
            val viewLeft = (center - view.measuredWidth / 2).roundToInt()
            view.layout(viewLeft, contentBottom - view.measuredHeight, viewLeft + view.measuredWidth, contentBottom)
        }
    }
}
