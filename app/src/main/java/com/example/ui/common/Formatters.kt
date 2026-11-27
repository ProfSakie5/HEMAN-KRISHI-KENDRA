package com.example.ui.common

import android.content.Context
import androidx.annotation.DrawableRes
import com.example.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val indianLocale = Locale("en", "IN")

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getCurrencyInstance(indianLocale)
        nf.minimumFractionDigits = 2
        nf.maximumFractionDigits = 2
        return nf.format(amount)
    }

    fun formatPlainAmount(amount: Double): String = String.format(Locale.US, "%.2f", amount)

    fun formatDateTime(timestamp: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", indianLocale).format(Date(timestamp))

    fun formatDateOnly(timestamp: Long): String =
        SimpleDateFormat("dd MMM yyyy", indianLocale).format(Date(timestamp))

    @DrawableRes
    fun resolveProductImageRes(context: Context, resName: String): Int {
        val id = context.resources.getIdentifier(resName, "drawable", context.packageName)
        return if (id != 0) id else R.drawable.img_cat_seeds_nutrition
    }
}
