package com.sophia.music.player

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarText
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.OnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.Template

/** Android Auto / Android Automotive now-playing screen.
 *
 * Drives playback through the same media-session button path the home-screen
 * widget and headphone buttons use, so the car head unit controls Sophia
 * exactly like everything else. */
class NowPlayingScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val context: Context = carContext

        fun mediaButton(keyCode: Int) {
            val down = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            }
            val up = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
            context.sendOrderedBroadcast(down, null)
            context.sendOrderedBroadcast(up, null)
        }

        val prevAction = Action.Builder()
            .setTitle(CarText.create("Previous"))
            .setIcon(CarIcon.APP_ICON)
            .setOnClickListener(OnClickListener { mediaButton(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
            .build()

        val playPauseAction = Action.Builder()
            .setTitle(CarText.create("Play / Pause"))
            .setIcon(CarIcon.APP_ICON)
            .setOnClickListener(OnClickListener { mediaButton(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
            .build()

        val nextAction = Action.Builder()
            .setTitle(CarText.create("Next"))
            .setIcon(CarIcon.APP_ICON)
            .setOnClickListener(OnClickListener { mediaButton(KeyEvent.KEYCODE_MEDIA_NEXT) })
            .build()

        val row = Row.Builder()
            .setTitle(CarText.create("Sophia Music").toCharSequence())
            .addText(CarText.create("Car mode").toCharSequence())
            .build()

        val itemList = ItemList.Builder()
            .addItem(row)
            .build()

        return ListTemplate.Builder()
            .setTitle(CarText.create("Sophia").toCharSequence())
            .setSingleList(itemList)
            .setActionStrip(
                ActionStrip.Builder()
                    .addAction(prevAction)
                    .addAction(playPauseAction)
                    .addAction(nextAction)
                    .build()
            )
            .build()
    }
}
