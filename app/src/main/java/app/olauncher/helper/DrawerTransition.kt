package app.olauncher.helper

import androidx.navigation.NavOptions
import app.olauncher.R
import app.olauncher.data.Prefs

object DrawerTransition {
    val labels = listOf(R.string.transition_instant, R.string.transition_fade, R.string.transition_slide)

    /** Animations used when the drawer opens (and closes), from the Transition Style setting. */
    fun navOptions(prefs: Prefs): NavOptions {
        val builder = NavOptions.Builder()
        when (prefs.drawerTransition) {
            1 -> builder.setEnterAnim(R.anim.fade_enter).setExitAnim(R.anim.fade_exit)
                .setPopEnterAnim(R.anim.fade_enter).setPopExitAnim(R.anim.fade_exit)

            // Two pages stacked: the drawer rises from the bottom while home moves up and out
            2 -> builder.setEnterAnim(R.anim.drawer_enter).setExitAnim(R.anim.home_exit_up)
                .setPopEnterAnim(R.anim.home_enter_down).setPopExitAnim(R.anim.drawer_exit)

            else -> builder.setEnterAnim(R.anim.none).setExitAnim(R.anim.none)
                .setPopEnterAnim(R.anim.none).setPopExitAnim(R.anim.none)
        }
        return builder.build()
    }
}
