package com.homehost.redmipad

import com.facebook.react.ReactActivity
import com.facebook.react.ReactActivityDelegate
import com.facebook.react.defaults.DefaultReactActivityDelegate

/**
 * The only React Native Activity in Mochi Hub.
 * Android Back is handled by ReactActivity and returns to the native arcade.
 */
class LittleWorldActivity : ReactActivity() {

    override fun getMainComponentName(): String = "MochiLittleWorld"

    override fun createReactActivityDelegate(): ReactActivityDelegate =
        DefaultReactActivityDelegate(this, mainComponentName)
}
