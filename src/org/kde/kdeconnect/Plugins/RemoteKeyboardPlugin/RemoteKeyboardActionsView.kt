package org.kde.kdeconnect.Plugins.RemoteKeyboardPlugin

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.view.children
import org.kde.kdeconnect_tp.R
import kotlin.math.roundToInt

/**
 * A view that shows available actions of the remote keyboard. This class is used in the
 * "remotekeyboard_actions" layout file and encapsulates the logic of "key presses" and
 * state updates. It also takes care of laying out the children in a row so that they
 * can have a fixed size.
 */
class RemoteKeyboardActionsView : LinearLayoutCompat {

    private var listener: Listener? = null

    private lateinit var switchView: ImageView
    private lateinit var stateView: ImageView
    private lateinit var settingsView: ImageView

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet, defStyle: Int) : super(context, attrs, defStyle)

    override fun onFinishInflate() {
        switchView = findViewById(R.id.remotekeyboard_switch)
        stateView = findViewById(R.id.remotekeyboard_state)
        settingsView = findViewById(R.id.remotekeyboard_settings)

        switchView.setOnClickListener {
            listener?.onSwitchPressed()
        }

        stateView.setOnClickListener {
            listener?.onStatePressed()
        }

        settingsView.setOnClickListener {
            listener?.onSettingsPressed()
        }

        super.onFinishInflate()
    }

    // Layout the children in a row with equally distributed space
    // The children are aligned to the bottom
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        if (!changed) return

        val contentWidth = right - left - paddingLeft - paddingRight
        val contentBottom = bottom - paddingBottom
        val spacing = contentWidth / (childCount + 1).toFloat()
        children.forEachIndexed { index, view ->
            val center = paddingLeft + (index + 1) * spacing
            val viewLeft = (center - view.measuredWidth / 2).roundToInt()
            view.layout(viewLeft, contentBottom - view.measuredHeight, viewLeft + view.measuredWidth, contentBottom)
        }
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun setState(connected: Boolean) {
        if (connected) {
            stateView.setImageResource(R.drawable.ic_phonelink_36dp)
        } else {
            stateView.setImageResource(R.drawable.ic_phonelink_off_36dp)
        }
    }

    interface Listener {
        fun onSwitchPressed()
        fun onStatePressed()
        fun onSettingsPressed()
    }
}
