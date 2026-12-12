package com.hearme.app.ui

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hearme.app.R
import com.hearme.app.data.SoundProfile
import com.hearme.app.data.isCustom
import com.hearme.app.domain.BuiltInSounds

fun timeAgo(t: Long, now: Long = System.currentTimeMillis()): String =
    DateUtils.getRelativeTimeSpanString(t, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()

@Composable
fun soundName(p: SoundProfile): String =
    if (p.isCustom()) p.customName.orEmpty()
    else BuiltInSounds.byKey(p.builtinKey)?.let { stringResource(it.nameRes) } ?: stringResource(R.string.app_name)
