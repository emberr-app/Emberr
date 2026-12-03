package com.emberr.domain.util.system

import android.content.Context
import android.widget.Toast
import org.koin.core.context.GlobalContext

actual fun showNativeToast(message: String, staysLonger: Boolean) {
    val context = GlobalContext.get().get<Context>()
    Toast.makeText(context, message, if (staysLonger) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}
