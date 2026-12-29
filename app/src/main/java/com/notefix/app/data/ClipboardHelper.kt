package com.notefix.app.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent

object ClipboardHelper {

    fun copyRichText(context: Context, html: String, plainText: String): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val clip = ClipData.newHtmlText("NoteFix Fixed Note", plainText, html)
            clipboard.setPrimaryClip(clip)
            true
        } catch (_: Exception) {
            copyPlainText(context, plainText)
        }
    }

    fun copyPlainText(context: Context, text: String, label: String = "NoteFix"): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readPlainText(context: Context): String? {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return null
            val clip = clipboard.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            clip.getItemAt(0).coerceToText(context)?.toString()
        } catch (_: Exception) {
            null
        }
    }

    fun shareText(
        context: Context,
        text: String,
        subject: String = "Fixed Note",
        htmlText: String? = null,
    ): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
                if (!htmlText.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_HTML_TEXT, htmlText)
                }
            }
            val chooser = Intent.createChooser(sendIntent, subject)
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
