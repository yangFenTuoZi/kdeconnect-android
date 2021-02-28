package org.kde.kdeconnect.Plugins.RemoteKeyboardPlugin

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView
import androidx.appcompat.widget.LinearLayoutCompat
import org.kde.kdeconnect_tp.R

/**
 * A view that shows connection details of the remote keyboard. This class corresponds to the
 * "remotekeyboard_details" layout file and encapsulates the logic of state updates.
 */
class RemoteKeyboardDetailsView : LinearLayoutCompat {

    private lateinit var titleView: TextView
    private lateinit var descriptionView: TextView

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet, defStyle: Int) : super(context, attrs, defStyle)

    override fun onFinishInflate() {
        titleView = findViewById(R.id.remotekeyboard_title)
        descriptionView = findViewById(R.id.remotekeyboard_description)
        super.onFinishInflate()
    }

    fun setState(connected: Boolean) {
        if (connected) {
            titleView.setText(R.string.remotekeyboard_connected_title)
            descriptionView.setText(R.string.remotekeyboard_connected)
        } else {
            titleView.setText(R.string.remotekeyboard_not_connected_title)
            descriptionView.setText(R.string.remotekeyboard_not_connected)
        }
    }

    companion object {
        private const val TAG = "RemoteKeyboardView"
    }
}
